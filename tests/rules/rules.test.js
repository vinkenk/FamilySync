// Firestore security-rules tests. Run: cd tests/rules && npm install && npm run test:emulator
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const path = require("node:path");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");
const {
  doc, getDoc, setDoc, updateDoc, deleteDoc, addDoc, collection, getDocs, query, where,
  writeBatch, arrayUnion, arrayRemove, increment,
} = require("firebase/firestore");

let env;

// Two families: the Garcias (ana = parent, sam = kid) and the Smiths (bob).
// eve is signed in but belongs to no family.
const GARCIA = "garcia";
const SMITH = "smith";

before(async () => {
  env = await initializeTestEnvironment({
    projectId: "demo-familysync",
    firestore: { rules: fs.readFileSync(path.join(__dirname, "../../firestore.rules"), "utf8") },
  });
});

after(async () => env.cleanup());

beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const seed = [
      ["users/ana", { name: "Ana", familyId: GARCIA }],
      ["users/sam", { name: "Sam", familyId: GARCIA }],
      ["users/bob", { name: "Bob", familyId: SMITH }],
      ["users/eve", { name: "Eve" }],
      [`families/${GARCIA}`, { name: "Garcias", inviteCode: "GAR123", ownerId: "ana" }],
      [`families/${GARCIA}/members/ana`, { name: "Ana", role: "PARENT", stars: 0 }],
      [`families/${GARCIA}/members/sam`, { name: "Sam", role: "CHILD", stars: 3 }],
      [`families/${GARCIA}/events/e1`, { title: "Dentist", startMillis: 1 }],
      [`families/${GARCIA}/messages/m1`, { text: "Hi", senderId: "ana" }],
      [`families/${SMITH}`, { name: "Smiths", inviteCode: "SMI456", ownerId: "bob" }],
      [`families/${SMITH}/members/bob`, { name: "Bob", role: "PARENT", stars: 0 }],
      ["invites/GAR123", { familyId: GARCIA }],
      ["invites/SMI456", { familyId: SMITH }],
      // A staycation the Garcias created, with invite code STAY99.
      ["sharedEvents/stay", {
        title: "Staycation", emoji: "🏖️", startMillis: 1, endMillis: 2, allDay: true,
        inviteCode: "STAY99", familyIds: [GARCIA], families: { [GARCIA]: "Garcias" },
        createdByFamily: GARCIA, createdBy: "ana",
      }],
      ["sharedEventInvites/STAY99", { eventId: "stay" }],
      // A third family, the Joneses (jo), who aren't friends with anyone.
      ["users/jo", { name: "Jo", familyId: "jones" }],
      ["families/jones", { name: "Joneses", inviteCode: "JON789", ownerId: "jo" }],
      ["families/jones/members/jo", { name: "Jo", role: "PARENT", stars: 0 }],
      // Friend codes (not the same as the codes for joining a family).
      ["friendInvites/FRGAR1", { familyId: GARCIA, familyName: "Garcias" }],
      ["friendInvites/FRSMI2", { familyId: SMITH, familyName: "Smiths" }],
      ["sharedEvents/stay/items/i1", { text: "Sunscreen", done: false }],
      ["sharedEvents/stay/messages/m1", { text: "Can't wait!", senderId: "ana" }],
    ];
    for (const [p, data] of seed) await setDoc(doc(db, p), data);
  });
});

const as = (uid) => env.authenticatedContext(uid).firestore();
const garciasJoinedBySmiths = () =>
  env.withSecurityRulesDisabled((ctx) =>
    updateDoc(doc(ctx.firestore(), "sharedEvents/stay"), {
      familyIds: [GARCIA, SMITH], families: { [GARCIA]: "Garcias", [SMITH]: "Smiths" },
    }));

// ------------------------------------------------------------ Families stay private

test("signed-out people can read nothing", async () => {
  const db = env.unauthenticatedContext().firestore();
  await assertFails(getDoc(doc(db, `families/${GARCIA}`)));
  await assertFails(getDoc(doc(db, "sharedEvents/stay")));
});

test("members read their own family's data", async () => {
  const db = as("sam");
  await assertSucceeds(getDoc(doc(db, `families/${GARCIA}`)));
  await assertSucceeds(getDoc(doc(db, `families/${GARCIA}/events/e1`)));
  await assertSucceeds(getDocs(collection(db, `families/${GARCIA}/members`)));
});

test("another family can't read or write a family's data", async () => {
  const db = as("bob");
  await assertFails(getDoc(doc(db, `families/${GARCIA}`)));
  await assertFails(getDoc(doc(db, `families/${GARCIA}/events/e1`)));
  await assertFails(getDoc(doc(db, `families/${GARCIA}/messages/m1`)));
  await assertFails(addDoc(collection(db, `families/${GARCIA}/events`), { title: "Sneaky" }));
});

test("people can only read their own profile", async () => {
  await assertSucceeds(getDoc(doc(as("ana"), "users/ana")));
  await assertFails(getDoc(doc(as("ana"), "users/sam")));
});

test("joining a family needs its invite code", async () => {
  const db = as("eve");
  await assertFails(setDoc(doc(db, `families/${GARCIA}/members/eve`), { name: "Eve", inviteCode: "WRONG1" }));
  await assertFails(setDoc(doc(db, `families/${GARCIA}/members/eve`), { name: "Eve", inviteCode: "SMI456" }));
  await assertSucceeds(setDoc(doc(db, `families/${GARCIA}/members/eve`), { name: "Eve", inviteCode: "GAR123" }));
});

test("nobody can add someone else as a member", async () => {
  await assertFails(setDoc(doc(as("ana"), `families/${GARCIA}/members/eve`), { name: "Eve", inviteCode: "GAR123" }));
});

test("members change their own profile, and only the stars of others", async () => {
  const db = as("sam");
  await assertSucceeds(updateDoc(doc(db, `families/${GARCIA}/members/sam`), { name: "Sammy" }));
  await assertFails(updateDoc(doc(db, `families/${GARCIA}/members/ana`), { name: "Hacked" }));
  await assertSucceeds(updateDoc(doc(db, `families/${GARCIA}/members/ana`), { stars: increment(1) }));
  await assertFails(updateDoc(doc(as("bob"), `families/${GARCIA}/members/sam`), { stars: increment(100) }));
});

test("pretending to be in a family (editing users/{uid}.familyId) doesn't give access", async () => {
  const db = as("eve");
  await assertSucceeds(setDoc(doc(db, "users/eve"), { name: "Eve", familyId: GARCIA }));
  await assertFails(getDoc(doc(db, `families/${GARCIA}`)));
  await assertFails(getDoc(doc(db, "sharedEvents/stay")));
});

// ------------------------------------------------------------ Shared events

test("a shared event is visible only to families taking part", async () => {
  await assertSucceeds(getDoc(doc(as("sam"), "sharedEvents/stay")));
  await assertFails(getDoc(doc(as("bob"), "sharedEvents/stay")));
  await assertFails(getDoc(doc(as("eve"), "sharedEvents/stay")));
});

test("a family can list its shared events (the calendar query)", async () => {
  const q = query(collection(as("ana"), "sharedEvents"), where("familyIds", "array-contains", GARCIA));
  await assertSucceeds(getDocs(q));
  const other = query(collection(as("bob"), "sharedEvents"), where("familyIds", "array-contains", GARCIA));
  await assertFails(getDocs(other));
});

test("creating a shared event (with its invite) works for your own family only", async () => {
  const db = as("bob");
  const batch = writeBatch(db);
  batch.set(doc(db, "sharedEvents/party"), {
    title: "Party", familyIds: [SMITH], families: { [SMITH]: "Smiths" },
    createdByFamily: SMITH, inviteCode: "PARTY1",
  });
  batch.set(doc(db, "sharedEventInvites/PARTY1"), { eventId: "party" });
  await assertSucceeds(batch.commit());

  await assertFails(setDoc(doc(db, "sharedEvents/fake"), {
    title: "Fake", familyIds: [GARCIA], createdByFamily: GARCIA, inviteCode: "FAKE11",
  }));
  await assertFails(setDoc(doc(db, "sharedEvents/fake2"), {
    title: "Fake", familyIds: [SMITH, GARCIA], createdByFamily: SMITH, inviteCode: "FAKE22",
  }));
});

test("another family joins a shared event with its code", async () => {
  const db = as("bob");
  await assertSucceeds(getDoc(doc(db, "sharedEventInvites/STAY99")));
  await assertSucceeds(updateDoc(doc(db, "sharedEvents/stay"), {
    familyIds: arrayUnion(SMITH), [`families.${SMITH}`]: "Smiths", joinCode: "STAY99",
  }));
  await assertSucceeds(getDoc(doc(db, "sharedEvents/stay")));
  await assertSucceeds(getDoc(doc(db, "sharedEvents/stay/items/i1")));
});

test("joining needs the right code, and you can only add your own family", async () => {
  await assertFails(updateDoc(doc(as("bob"), "sharedEvents/stay"), {
    familyIds: arrayUnion(SMITH), joinCode: "WRONG9",
  }));
  await assertFails(updateDoc(doc(as("bob"), "sharedEvents/stay"), {
    familyIds: arrayUnion(SMITH, "someone-else"), joinCode: "STAY99",
  }));
  await assertFails(updateDoc(doc(as("bob"), "sharedEvents/stay"), {
    familyIds: arrayUnion(SMITH), title: "Renamed", joinCode: "STAY99",
  }));
  await assertFails(updateDoc(doc(as("eve"), "sharedEvents/stay"), {
    familyIds: arrayUnion("evefam"), joinCode: "STAY99",
  }));
});

test("families can leave, but can't remove each other", async () => {
  await garciasJoinedBySmiths();
  await assertFails(updateDoc(doc(as("bob"), "sharedEvents/stay"), { familyIds: arrayRemove(GARCIA) }));
  await assertSucceeds(updateDoc(doc(as("bob"), "sharedEvents/stay"), { familyIds: arrayRemove(SMITH) }));
  await assertFails(getDoc(doc(as("bob"), "sharedEvents/stay")));
});

test("only the family that created a shared event can delete it", async () => {
  await garciasJoinedBySmiths();
  await assertFails(deleteDoc(doc(as("bob"), "sharedEvents/stay")));
  await assertSucceeds(deleteDoc(doc(as("sam"), "sharedEvents/stay")));
});

test("each family sets who's going only for its own members", async () => {
  await garciasJoinedBySmiths();
  await assertSucceeds(setDoc(doc(as("ana"), "sharedEvents/stay/attendees/sam"), { familyId: GARCIA, going: true }));
  await assertFails(setDoc(doc(as("bob"), "sharedEvents/stay/attendees/sam"), { familyId: SMITH, going: false }));
  await assertFails(setDoc(doc(as("bob"), "sharedEvents/stay/attendees/ana"), { familyId: GARCIA, going: false }));
  await assertSucceeds(setDoc(doc(as("bob"), "sharedEvents/stay/attendees/bob"), { familyId: SMITH, going: true }));
});

test("shared list and chat: families taking part only, and no pretending to be someone else", async () => {
  await garciasJoinedBySmiths();
  await assertSucceeds(addDoc(collection(as("bob"), "sharedEvents/stay/items"), { text: "BBQ", done: false }));
  await assertFails(addDoc(collection(as("eve"), "sharedEvents/stay/items"), { text: "Spam" }));
  await assertSucceeds(addDoc(collection(as("bob"), "sharedEvents/stay/messages"), { text: "Hi!", senderId: "bob" }));
  await assertFails(addDoc(collection(as("bob"), "sharedEvents/stay/messages"), { text: "Hi!", senderId: "ana" }));
  await assertFails(deleteDoc(doc(as("bob"), "sharedEvents/stay/messages/m1")));
  await assertFails(getDocs(collection(as("eve"), "sharedEvents/stay/messages")));
});

test("ticking off a shared item gives a star in your own family", async () => {
  await garciasJoinedBySmiths();
  const db = as("bob");
  const batch = writeBatch(db);
  batch.update(doc(db, "sharedEvents/stay/items/i1"), { done: true, doneBy: "bob", doneByFamily: SMITH });
  batch.update(doc(db, `families/${SMITH}/members/bob`), { stars: increment(1) });
  await assertSucceeds(batch.commit());
});


// ------------------------------------------------------------ Friend families

const FRIENDS = `${GARCIA}_${SMITH}`; // "garcia" < "smith", so this is the sorted id
const friendship = (code) => ({
  familyIds: [GARCIA, SMITH], familyNames: { [GARCIA]: "Garcias", [SMITH]: "Smiths" }, code,
});
const garciasAndSmithsAreFriends = () =>
  env.withSecurityRulesDisabled((ctx) => setDoc(doc(ctx.firestore(), `friendships/${FRIENDS}`), friendship("FRGAR1")));
const awayCopy = { familyId: GARCIA, familyName: "Garcias", visibility: "away", startMillis: 10, endMillis: 20, allDay: true };

test("only parents make friend codes, and only for their own family", async () => {
  await assertSucceeds(setDoc(doc(as("ana"), "friendInvites/NEWGA1"), { familyId: GARCIA, familyName: "Garcias" }));
  await assertFails(setDoc(doc(as("sam"), "friendInvites/NEWGA2"), { familyId: GARCIA, familyName: "Garcias" }));
  await assertFails(setDoc(doc(as("ana"), "friendInvites/NEWSM1"), { familyId: SMITH, familyName: "Smiths" }));
  await assertFails(getDocs(collection(as("ana"), "friendInvites")));
});

test("a parent links families with the other family's friend code", async () => {
  // Bob (Smiths) uses the Garcias' friend code.
  await assertSucceeds(setDoc(doc(as("bob"), `friendships/${FRIENDS}`), friendship("FRGAR1")));
});

test("linking needs a real friend code from the other family, and a parent", async () => {
  await assertFails(setDoc(doc(as("bob"), `friendships/${FRIENDS}`), friendship("NOPE00")));
  // A family invite code isn't a friend code.
  await assertFails(setDoc(doc(as("bob"), `friendships/${FRIENDS}`), friendship("GAR123")));
  // Your own family's friend code doesn't link you to anyone.
  await assertFails(setDoc(doc(as("bob"), `friendships/${FRIENDS}`), friendship("FRSMI2")));
  // Sam is a child.
  await assertFails(setDoc(doc(as("sam"), `friendships/${FRIENDS}`), friendship("FRSMI2")));
  // Jo can't link the Garcias and Smiths to each other.
  await assertFails(setDoc(doc(as("jo"), `friendships/${FRIENDS}`), friendship("FRGAR1")));
  // The id must be the two sorted family ids.
  await assertFails(setDoc(doc(as("bob"), `friendships/${SMITH}_${GARCIA}`), {
    ...friendship("FRGAR1"), familyIds: [SMITH, GARCIA],
  }));
});

test("only the two friend families can see their link", async () => {
  await garciasAndSmithsAreFriends();
  await assertSucceeds(getDocs(query(collection(as("sam"), "friendships"), where("familyIds", "array-contains", GARCIA))));
  await assertSucceeds(getDoc(doc(as("bob"), `friendships/${FRIENDS}`)));
  await assertFails(getDoc(doc(as("jo"), `friendships/${FRIENDS}`)));
  await assertFails(getDocs(query(collection(as("jo"), "friendships"), where("familyIds", "array-contains", GARCIA))));
});

test("'Away' copies hold dates only, and each family writes only its own", async () => {
  await garciasAndSmithsAreFriends();
  const sam = as("sam");
  await assertSucceeds(setDoc(doc(sam, `friendships/${FRIENDS}/events/${GARCIA}_e1`), awayCopy));
  // An "Away" copy can't carry the title.
  await assertFails(setDoc(doc(sam, `friendships/${FRIENDS}/events/${GARCIA}_e2`), { ...awayCopy, title: "Trip to the US" }));
  // "Everything" copies can.
  await assertSucceeds(setDoc(doc(sam, `friendships/${FRIENDS}/events/${GARCIA}_e3`), {
    ...awayCopy, visibility: "full", title: "Pool party", notes: "Bring towels", emoji: "🎉",
  }));
  // No writing events as the Smiths, or under the Smiths' ids.
  await assertFails(setDoc(doc(sam, `friendships/${FRIENDS}/events/${SMITH}_e4`), { ...awayCopy, familyId: SMITH }));
  await assertFails(setDoc(doc(sam, `friendships/${FRIENDS}/events/${SMITH}_e5`), awayCopy));
  // The Joneses aren't in this friendship.
  await assertFails(setDoc(doc(as("jo"), `friendships/${FRIENDS}/events/jones_e1`), { ...awayCopy, familyId: "jones" }));
});

test("friends read each other's shared events; other families can't", async () => {
  await garciasAndSmithsAreFriends();
  await env.withSecurityRulesDisabled((ctx) =>
    setDoc(doc(ctx.firestore(), `friendships/${FRIENDS}/events/${GARCIA}_e1`), awayCopy));
  await assertSucceeds(getDocs(query(collection(as("bob"), `friendships/${FRIENDS}/events`), where("familyId", "==", GARCIA))));
  await assertFails(getDocs(collection(as("jo"), `friendships/${FRIENDS}/events`)));
  // Friends still can't read the family's private calendar.
  await assertFails(getDocs(collection(as("bob"), `families/${GARCIA}/events`)));
});

test("only a parent unlinks, and then the events are out of reach", async () => {
  await garciasAndSmithsAreFriends();
  await env.withSecurityRulesDisabled((ctx) =>
    setDoc(doc(ctx.firestore(), `friendships/${FRIENDS}/events/${GARCIA}_e1`), awayCopy));
  await assertFails(deleteDoc(doc(as("sam"), `friendships/${FRIENDS}`)));
  await assertFails(deleteDoc(doc(as("jo"), `friendships/${FRIENDS}`)));
  await assertSucceeds(deleteDoc(doc(as("bob"), `friendships/${FRIENDS}/events/${GARCIA}_e1`)));
  await assertSucceeds(deleteDoc(doc(as("bob"), `friendships/${FRIENDS}`)));
  await assertFails(getDocs(collection(as("bob"), `friendships/${FRIENDS}/events`)));
});

test("a child can't make themselves a parent; a parent can edit their profile", async () => {
  await assertFails(updateDoc(doc(as("sam"), `families/${GARCIA}/members/sam`), { role: "PARENT" }));
  await assertSucceeds(updateDoc(doc(as("sam"), `families/${GARCIA}/members/sam`), { name: "Sammy", emoji: "🦖" }));
  await assertSucceeds(updateDoc(doc(as("ana"), `families/${GARCIA}/members/ana`), { role: "OTHER" }));
});
