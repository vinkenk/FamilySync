/**
 * FamilySync push notifications.
 *
 * Each function runs when something is written to Firestore and sends a
 * data-only message to the other family members' phones. The app (PushService)
 * decides how to show it. People who turned an alert off in the app's
 * Notifications settings (users/{uid}.notify) are skipped.
 *
 * Deploy: firebase deploy --only functions   (needs the Blaze plan)
 */
const { onDocumentCreated, onDocumentUpdated } = require("firebase-functions/v2/firestore");
const { logger } = require("firebase-functions");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

initializeApp();
const db = getFirestore();

const DEAD_TOKEN_ERRORS = new Set([
  "messaging/registration-token-not-registered",
  "messaging/invalid-registration-token",
]);

const short = (text, max = 140) => (text && text.length > max ? text.slice(0, max - 1) + "…" : text || "");

/**
 * Sends `data` to every member of family `fid` except `exclude`, or only to `only`,
 * who hasn't turned off the `pref` alert. Removes tokens of uninstalled apps.
 */
async function notifyFamily(fid, { pref, data, exclude = [], only = null }) {
  const members = await db.collection(`families/${fid}/members`).get();
  let uids = members.docs.map((d) => d.id).filter((uid) => !exclude.includes(uid));
  if (only) uids = uids.filter((uid) => only.includes(uid));

  await Promise.all(
    uids.map(async (uid) => {
      const user = await db.doc(`users/${uid}`).get();
      if (!user.exists) return;
      const choices = user.get("notify") || {};
      if (choices[pref] === false) return;
      const tokens = user.get("fcmTokens") || [];
      if (tokens.length === 0) return;

      const result = await getMessaging().sendEachForMulticast({
        tokens,
        data,
        android: { priority: "high" },
      });
      const dead = tokens.filter((_, i) => {
        const r = result.responses[i];
        return !r.success && r.error && DEAD_TOKEN_ERRORS.has(r.error.code);
      });
      if (dead.length) await user.ref.update({ fcmTokens: FieldValue.arrayRemove(...dead) });
    }),
  );
}

// 💬 New chat message
exports.onMessageCreated = onDocumentCreated("families/{fid}/messages/{messageId}", async (event) => {
  const msg = event.data && event.data.data();
  if (!msg) return;
  await notifyFamily(event.params.fid, {
    pref: "messages",
    exclude: [msg.senderId],
    data: {
      type: "message",
      title: msg.senderName || "Family chat",
      body: short(msg.text),
      tag: `chat-${event.params.fid}`,
    },
  });
});

// 📅 New calendar event (the phone adds the time in its own time zone)
exports.onEventCreated = onDocumentCreated("families/{fid}/events/{eventId}", async (event) => {
  const e = event.data && event.data.data();
  if (!e) return;
  await notifyFamily(event.params.fid, {
    pref: "events",
    exclude: [e.createdBy],
    data: {
      type: "event",
      title: "New family event",
      body: short(`${e.createdByName || "Someone"} added ${e.title}`),
      startMillis: String(e.startMillis || 0),
      allDay: String(Boolean(e.allDay)),
      tag: `event-${event.params.eventId}`,
    },
  });
});

// 🛒 Item added to a list (one notification per list, replaced by the latest)
exports.onListItemCreated = onDocumentCreated("families/{fid}/lists/{listId}/items/{itemId}", async (event) => {
  const item = event.data && event.data.data();
  if (!item || item.restored) return; // "Undo" puts items back; don't announce them twice
  const list = await db.doc(`families/${event.params.fid}/lists/${event.params.listId}`).get();
  await notifyFamily(event.params.fid, {
    pref: "lists",
    exclude: item.createdBy ? [item.createdBy] : [],
    data: {
      type: "list",
      title: list.get("name") || "Lists",
      body: short(`${item.createdByName || "Someone"} added ${item.text}`),
      tag: `list-${event.params.listId}`,
    },
  });
});

// ✅ To-do assigned to someone (only they are told)
exports.onListItemAssigned = onDocumentUpdated("families/{fid}/lists/{listId}/items/{itemId}", async (event) => {
  const before = event.data && event.data.before.data();
  const after = event.data && event.data.after.data();
  if (!before || !after) return;
  const assignee = after.assigneeId;
  if (!assignee || assignee === before.assigneeId || assignee === after.assignedBy) return;
  await notifyFamily(event.params.fid, {
    pref: "assigned",
    only: [assignee],
    data: {
      type: "assigned",
      title: "New to-do for you",
      body: short(`${after.assignedByName || "Someone"} assigned you: ${after.text}`),
      tag: `assigned-${event.params.itemId}`,
    },
  });
  logger.info("Assignment notification sent", { fid: event.params.fid });
});

// 🤝 Shared plans between families -------------------------------------------

// 💬 Message in a shared plan's chat: tell everyone in every family taking part
exports.onSharedMessageCreated = onDocumentCreated("sharedEvents/{sid}/messages/{messageId}", async (event) => {
  const msg = event.data && event.data.data();
  if (!msg) return;
  const plan = await db.doc(`sharedEvents/${event.params.sid}`).get();
  if (!plan.exists) return;
  const familyIds = plan.get("familyIds") || [];
  await Promise.all(
    familyIds.map((fid) =>
      notifyFamily(fid, {
        pref: "messages",
        exclude: [msg.senderId],
        data: {
          type: "message",
          title: `${plan.get("emoji") || "🤝"} ${plan.get("title") || "Shared plan"}`,
          body: short(`${msg.senderName || "Someone"} (${msg.familyName || "another family"}): ${msg.text}`),
          tag: `shared-chat-${event.params.sid}`,
        },
      }),
    ),
  );
});

// 🎉 Another family joined a shared plan: tell the families already in it
exports.onSharedEventJoined = onDocumentUpdated("sharedEvents/{sid}", async (event) => {
  const before = event.data && event.data.before.data();
  const after = event.data && event.data.after.data();
  if (!before || !after) return;
  const old = before.familyIds || [];
  const joined = (after.familyIds || []).filter((fid) => !old.includes(fid));
  if (joined.length === 0) return;
  const names = joined.map((fid) => (after.families || {})[fid] || "A family").join(" & ");
  await Promise.all(
    old.map((fid) =>
      notifyFamily(fid, {
        pref: "events",
        data: {
          type: "event",
          title: `${after.emoji || "🤝"} ${after.title || "Shared plan"}`,
          body: short(`${names} joined your plan! 🎉`),
          tag: `shared-joined-${event.params.sid}`,
        },
      }),
    ),
  );
});
