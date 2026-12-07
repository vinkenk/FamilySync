// Database security tests for supabase/schema.sql.
// Needs a Postgres with supabase/tests/supabase-stub.sql and supabase/schema.sql loaded
// (see the README). DATABASE_URL picks the database.
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const { Client } = require("pg");

const db = new Client({ connectionString: process.env.DATABASE_URL || "postgres://postgres@127.0.0.1:5433/familysync" });

// People: the Garcias (ana = parent, sam = kid), the Smiths (bob), the Joneses (jo).
// eve is signed up but in no family.
const U = {
  ana: "00000000-0000-0000-0000-0000000000a1",
  sam: "00000000-0000-0000-0000-0000000000a2",
  bob: "00000000-0000-0000-0000-0000000000b1",
  jo: "00000000-0000-0000-0000-0000000000c1",
  eve: "00000000-0000-0000-0000-0000000000e1",
};
const GARCIA = "aaaaaaaa-0000-0000-0000-000000000001";
const SMITH = "bbbbbbbb-0000-0000-0000-000000000001";
const JONES = "cccccccc-0000-0000-0000-000000000001";
const E1 = "eeeeeeee-0000-0000-0000-000000000001";
const L1 = "11111111-0000-0000-0000-000000000001";
const I1 = "11111111-0000-0000-0000-0000000000f1";
const M1 = "22222222-0000-0000-0000-000000000001";
const R1 = "33333333-0000-0000-0000-000000000001";
const STAY = "44444444-0000-0000-0000-000000000001";
const SI1 = "44444444-0000-0000-0000-0000000000f1";

/** Runs one statement as a signed-in person (or signed out with null), like the app would. */
async function as(who, sql, params = []) {
  await db.query("begin");
  try {
    await db.query(who ? "set local role authenticated" : "set local role anon");
    await db.query("select set_config('request.jwt.claim.sub', $1, true)", [who ? U[who] : ""]);
    const result = await db.query(sql, params);
    await db.query("commit");
    return result;
  } catch (e) {
    await db.query("rollback");
    throw e;
  }
}
const rows = async (who, sql, params) => (await as(who, sql, params)).rows;
const count = async (who, sql, params) => (await as(who, sql, params)).rowCount;
const denied = (promise) => assert.rejects(promise);
const stars = async (uid) => (await db.query("select stars from members where user_id = $1", [uid])).rows[0].stars;

before(async () => db.connect());
after(async () => db.end());

beforeEach(async () => {
  await db.query("truncate auth.users, public.families cascade");
  const seed = [
    ["insert into auth.users (id, email, raw_user_meta_data) values ($1,'ana@x','{\"name\":\"Ana\"}'),($2,'sam@x','{\"name\":\"Sam\"}'),($3,'bob@x','{\"name\":\"Bob\"}'),($4,'jo@x','{\"name\":\"Jo\"}'),($5,'eve@x','{\"name\":\"Eve\"}')",
      [U.ana, U.sam, U.bob, U.jo, U.eve]],
    ["insert into families (id, name, invite_code, friend_code, owner_id) values ($1,'Garcias','GAR123','FRGAR1',$4),($2,'Smiths','SMI456','FRSMI2',$5),($3,'Joneses','JON789',null,$6)",
      [GARCIA, SMITH, JONES, U.ana, U.bob, U.jo]],
    ["insert into members (family_id, user_id, name, role, stars) values ($1,$3,'Ana','PARENT',0),($1,$4,'Sam','CHILD',3),($2,$5,'Bob','PARENT',0),($6,$7,'Jo','PARENT',0)",
      [GARCIA, SMITH, U.ana, U.sam, U.bob, JONES, U.jo]],
    ["update profiles set family_id = case id when $1 then $4::uuid when $2 then $4::uuid when $3 then $5::uuid when $6 then $7::uuid end where id in ($1,$2,$3,$6)",
      [U.ana, U.sam, U.bob, GARCIA, SMITH, U.jo, JONES]],
    ["insert into events (id, family_id, title, start_millis, created_by) values ($1,$2,'Dentist',1,$3)", [E1, GARCIA, U.ana]],
    ["insert into lists (id, family_id, name, type) values ($1,$2,'Shopping','SHOPPING')", [L1, GARCIA]],
    ["insert into list_items (id, list_id, family_id, text, stars) values ($1,$2,$3,'Milk',1)", [I1, L1, GARCIA]],
    ["insert into messages (id, family_id, sender_id, sender_name, text) values ($1,$2,$3,'Ana','Hi')", [M1, GARCIA, U.ana]],
    ["insert into rewards (id, family_id, title, emoji, cost) values ($1,$2,'Ice cream','🍦',2)", [R1, GARCIA]],
    ["insert into shared_events (id, title, start_millis, end_millis, invite_code, created_by_family, created_by) values ($1,'Staycation',1,2,'STAY99',$2,$3)", [STAY, GARCIA, U.ana]],
    ["insert into shared_event_families (event_id, family_id, family_name) values ($1,$2,'Garcias')", [STAY, GARCIA]],
    ["insert into shared_items (id, event_id, text) values ($1,$2,'Sunscreen')", [SI1, STAY]],
    ["insert into shared_messages (event_id, sender_id, text) values ($1,$2,'Can''t wait!')", [STAY, U.ana]],
  ];
  for (const [sql, params] of seed) await db.query(sql, params);
});

// ------------------------------------------------------------ Families stay private

test("signed-out people can read nothing and call nothing", async () => {
  assert.equal(await count(null, "select * from families"), 0);
  assert.equal(await count(null, "select * from events"), 0);
  assert.equal(await count(null, "select * from shared_events"), 0);
  await denied(as(null, "select join_family('GAR123','Mallory','PARENT','')"));
});

test("members read their own family's data", async () => {
  assert.equal(await count("sam", "select * from events"), 1);
  assert.equal(await count("sam", "select * from members"), 2);
  assert.equal(await count("sam", "select * from messages"), 1);
  assert.equal(await count("sam", "select * from list_items"), 1);
  assert.equal((await rows("sam", "select invite_code from families"))[0].invite_code, "GAR123");
});

test("another family can't read or change a family's data", async () => {
  assert.equal(await count("bob", "select * from events where family_id = $1", [GARCIA]), 0);
  assert.equal(await count("bob", "select * from families where id = $1", [GARCIA]), 0);
  await denied(as("bob", "insert into events (family_id, title, start_millis) values ($1,'Hack',1)", [GARCIA]));
  assert.equal(await count("bob", "update events set title = 'Hacked' where id = $1", [E1]), 0);
  assert.equal(await count("bob", "delete from messages where id = $1", [M1]), 0);
  // An item can't be moved into another family's list either.
  await denied(as("bob", "insert into list_items (list_id, family_id, text) values ($1,$2,'Sneaky')", [L1, SMITH]));
});

test("people read and change only their own profile", async () => {
  assert.equal(await count("ana", "select * from profiles"), 1);
  assert.equal(await count("ana", "update profiles set theme = 'dino' where id = $1", [U.bob]), 0);
  assert.equal(await count("ana", "update profiles set name = 'Ana G', theme = 'dino' where id = $1", [U.ana]), 1);
  // Can't point your profile at another family to get into it.
  await denied(as("eve", "update profiles set family_id = $1 where id = $2", [GARCIA, U.eve]));
});

test("joining a family needs its invite code", async () => {
  assert.equal((await rows("eve", "select join_family('WRONG1','Eve','CHILD','') as id"))[0].id, null);
  await denied(as("eve", "insert into members (family_id, user_id, name) values ($1,$2,'Eve')", [GARCIA, U.eve]));
  await as("eve", "select join_family(' gar123 ','Eve','CHILD','🐼')");
  assert.equal(await count("eve", "select * from events"), 1);
  // Only one family per person (for now).
  await denied(as("eve", "select join_family('SMI456','Eve','CHILD','')"));
});

test("creating a family makes you its first member", async () => {
  const fid = (await rows("eve", "select create_family('Evans','Eve','PARENT','🦉') as id"))[0].id;
  const fam = await rows("eve", "select * from families");
  assert.equal(fam.length, 1);
  assert.equal(fam[0].id, fid);
  assert.match(fam[0].invite_code, /^[A-HJ-NP-Z2-9]{6}$/);
  assert.equal((await rows("eve", "select family_id from profiles"))[0].family_id, fid);
});

test("nobody can add someone else as a member, or edit members directly", async () => {
  await denied(as("ana", "insert into members (family_id, user_id, name) values ($1,$2,'Eve')", [GARCIA, U.eve]));
  assert.equal(await count("sam", "update members set stars = 100 where user_id = $1", [U.sam]), 0);
  assert.equal(await stars(U.sam), 3);
  // Family codes and owner can't be changed; the name can.
  await denied(as("ana", "update families set invite_code = 'EASY11' where id = $1", [GARCIA]));
  assert.equal(await count("ana", "update families set name = 'The Garcias' where id = $1", [GARCIA]), 1);
});

test("a child can't make themselves a parent; a parent can edit their profile", async () => {
  await denied(as("sam", "select update_my_profile('Sam','PARENT','🦖')"));
  await as("sam", "select update_my_profile('Sammy','CHILD','🦖')");
  assert.equal((await db.query("select name, emoji from members where user_id = $1", [U.sam])).rows[0].emoji, "🦖");
  await as("ana", "select update_my_profile('Ana','OTHER','🦊')");
});

// ------------------------------------------------------------ Video calls

const callLink = async (fid) => (await db.query("select call_link from families where id = $1", [fid])).rows[0].call_link;
const messenger = async (uid) => (await db.query("select messenger from members where user_id = $1", [uid])).rows[0].messenger;

test("only a parent sets the family call link, and only to a web link", async () => {
  await as("ana", "select set_call_link('https://m.me/j/AbCdEf123')");
  assert.equal(await callLink(GARCIA), "https://m.me/j/AbCdEf123");
  // A child can't change it, and nobody can change it directly.
  await denied(as("sam", "select set_call_link('https://evil.example/call')"));
  await denied(as("ana", "update families set call_link = 'https://x.example' where id = $1", [GARCIA]));
  await denied(as("eve", "select set_call_link('https://m.me/j/xyz')"));
  // Only https links: no app-launching or script links.
  await denied(as("ana", "select set_call_link('javascript:alert(1)')"));
  await denied(as("ana", "select set_call_link('intent://call#Intent;end')"));
  await denied(as("ana", "select set_call_link('http://m.me/j/xyz')"));
  await denied(as("ana", "select set_call_link($1)", ["https://m.me/" + "x".repeat(500)]));
  // A parent can clear it again.
  await as("ana", "select set_call_link('')");
  assert.equal(await callLink(GARCIA), "");
  // Another family's parent only changes their own family's link.
  await as("bob", "select set_call_link('https://meet.google.com/abc-defg-hij')");
  assert.equal(await callLink(GARCIA), "");
  assert.equal(await callLink(SMITH), "https://meet.google.com/abc-defg-hij");
});

test("everyone sets only their own Messenger username; only their family sees it", async () => {
  await as("sam", "select set_my_messenger('sam.garcia.7')");
  assert.equal(await messenger(U.sam), "sam.garcia.7");
  assert.equal((await rows("ana", "select messenger from members where user_id = $1", [U.sam]))[0].messenger, "sam.garcia.7");
  assert.equal(await count("bob", "select messenger from members where user_id = $1", [U.sam]), 0);
  // Not a username: rejected.
  await denied(as("sam", "select set_my_messenger('https://evil.example')"));
  await denied(as("sam", "select set_my_messenger('a b')"));
  await denied(as("sam", "select set_my_messenger($1)", ["x".repeat(51)]));
  assert.equal(await messenger(U.sam), "sam.garcia.7");
  // Nobody edits someone else's directly, and you need to be in a family.
  assert.equal(await count("ana", "update members set messenger = 'ana' where user_id = $1", [U.sam]), 0);
  await denied(as("eve", "select set_my_messenger('eve')"));
  await as("sam", "select set_my_messenger('')");
  assert.equal(await messenger(U.sam), "");
});

// ------------------------------------------------------------ Stars and rewards

test("ticking a job gives stars to whoever ticked it, un-ticking takes them back", async () => {
  await denied(as("sam", "update list_items set done = true where id = $1", [I1]));
  await as("sam", "select set_item_done($1, true)", [I1]);
  assert.equal(await stars(U.sam), 4);
  await as("sam", "select set_item_done($1, true)", [I1]); // ticking twice doesn't pay twice
  assert.equal(await stars(U.sam), 4);
  await as("ana", "select set_item_done($1, false)", [I1]);
  assert.equal(await stars(U.sam), 3);
  await denied(as("bob", "select set_item_done($1, true)", [I1]));
});

test("only parents add rewards; spending stars needs enough of them", async () => {
  await denied(as("sam", "insert into rewards (family_id, title, cost) values ($1,'Free candy',1)", [GARCIA]));
  await as("ana", "insert into rewards (family_id, title, cost) values ($1,'Movie night',10)", [GARCIA]);
  assert.equal((await rows("sam", "select redeem_reward($1) as ok", [R1]))[0].ok, true);
  assert.equal(await stars(U.sam), 1);
  assert.equal((await rows("sam", "select redeem_reward($1) as ok", [R1]))[0].ok, false);
  assert.equal(await count("sam", "select * from messages where text like '%Ice cream%'"), 1);
  await denied(as("bob", "select redeem_reward($1)", [R1]));
});

test("chat: post and delete only as yourself; reactions for your family only", async () => {
  await denied(as("sam", "insert into messages (family_id, sender_id, text) values ($1,$2,'I am Ana')", [GARCIA, U.ana]));
  await as("sam", "insert into messages (family_id, sender_id, sender_name, text) values ($1,$2,'Sam','Hello')", [GARCIA, U.sam]);
  assert.equal(await count("sam", "delete from messages where id = $1", [M1]), 0);
  await as("sam", "select toggle_reaction($1,'❤️',true)", [M1]);
  assert.deepEqual((await rows("ana", "select reactions from messages where id = $1", [M1]))[0].reactions, { "❤️": [U.sam] });
  await as("sam", "select toggle_reaction($1,'❤️',false)", [M1]);
  assert.deepEqual((await rows("ana", "select reactions from messages where id = $1", [M1]))[0].reactions, {});
  await denied(as("bob", "select toggle_reaction($1,'👎',true)", [M1]));
});

// ------------------------------------------------------------ Shared plans

test("a shared plan is visible only to families taking part", async () => {
  assert.equal(await count("ana", "select * from shared_events"), 1);
  assert.equal(await count("bob", "select * from shared_events"), 0);
  assert.equal(await count("bob", "select * from shared_items"), 0);
  assert.equal(await count("bob", "select * from shared_messages"), 0);
});

test("another family joins a shared plan with its code", async () => {
  assert.equal((await rows("bob", "select join_shared_event('NOPE00') as id"))[0].id, null);
  assert.equal((await rows("bob", "select join_shared_event('stay99') as id"))[0].id, STAY);
  assert.equal(await count("bob", "select * from shared_events"), 1);
  assert.equal(await count("bob", "select * from shared_items"), 1);
  assert.equal(await count("bob", "select * from shared_event_families"), 2);
  assert.equal(await count("jo", "select * from shared_events"), 0);
});

test("families can leave; only the creating family deletes the plan", async () => {
  await as("bob", "select join_shared_event('STAY99')");
  assert.equal(await count("bob", "delete from shared_events where id = $1", [STAY]), 0);
  await as("bob", "select leave_shared_event($1)", [STAY]);
  assert.equal(await count("bob", "select * from shared_events"), 0);
  assert.equal(await count("ana", "select * from shared_event_families"), 1);
  assert.equal(await count("ana", "delete from shared_events where id = $1", [STAY]), 1);
});

test("each family sets who's going only for its own members", async () => {
  await as("bob", "select join_shared_event('STAY99')");
  await as("bob", "insert into shared_attendees (event_id, user_id, family_id, name) values ($1,$2,$3,'Bob')", [STAY, U.bob, SMITH]);
  await denied(as("bob", "insert into shared_attendees (event_id, user_id, family_id, name) values ($1,$2,$3,'Sam')", [STAY, U.sam, SMITH]));
  await denied(as("bob", "insert into shared_attendees (event_id, user_id, family_id, name) values ($1,$2,$3,'Sam')", [STAY, U.sam, GARCIA]));
  await as("ana", "insert into shared_attendees (event_id, user_id, family_id, name, going) values ($1,$2,$3,'Sam',false)", [STAY, U.sam, GARCIA]);
  assert.equal(await count("bob", "update shared_attendees set going = true where user_id = $1", [U.sam]), 0);
  assert.equal(await count("bob", "select * from shared_attendees"), 2);
});

test("shared chat: families taking part only, posting as yourself", async () => {
  await as("bob", "select join_shared_event('STAY99')");
  await denied(as("bob", "insert into shared_messages (event_id, sender_id, text) values ($1,$2,'From Ana')", [STAY, U.ana]));
  await as("bob", "insert into shared_messages (event_id, sender_id, text) values ($1,$2,'Hi all')", [STAY, U.bob]);
  await denied(as("jo", "insert into shared_messages (event_id, sender_id, text) values ($1,$2,'Let me in')", [STAY, U.jo]));
});

test("ticking a shared item gives a star in your own family", async () => {
  await as("bob", "select join_shared_event('STAY99')");
  await denied(as("bob", "update shared_items set done = true where id = $1", [SI1]));
  await as("bob", "select set_shared_item_done($1, true)", [SI1]);
  assert.equal(await stars(U.bob), 1);
  // Someone in another family un-ticking it doesn't take Bob's star.
  await as("sam", "select set_shared_item_done($1, false)", [SI1]);
  assert.equal(await stars(U.bob), 1);
  await denied(as("jo", "select set_shared_item_done($1, true)", [SI1]));
});

// ------------------------------------------------------------ Friend families

const linkGarciasAndSmiths = () => as("bob", "select link_friend('FRGAR1')");

test("only parents see and renew the friend code", async () => {
  await denied(as("sam", "select friend_code()"));
  assert.equal((await rows("ana", "select friend_code() as c"))[0].c, "FRGAR1");
  const fresh = (await rows("ana", "select friend_code(true) as c"))[0].c;
  assert.notEqual(fresh, "FRGAR1");
  assert.equal((await rows("jo", "select friend_code() as c"))[0].c.length, 6); // made on first ask
});

test("a parent links families with the other family's friend code", async () => {
  assert.equal((await rows("bob", "select link_friend('frgar1') as name"))[0].name, "Garcias");
  await denied(linkGarciasAndSmiths()); // already friends
});

test("linking needs a real friend code from another family, and a parent", async () => {
  const none = async (code) => (await rows("bob", "select link_friend($1) as name", [code]))[0].name;
  assert.equal(await none("NOPE00"), null);
  assert.equal(await none("GAR123"), null); // a family invite code isn't a friend code
  await denied(as("bob", "select link_friend('FRSMI2')")); // your own code
  await denied(as("sam", "select link_friend('FRSMI2')")); // Sam is a child
  await denied(as("eve", "select link_friend('FRGAR1')")); // not in a family
  await denied(as("ana", "insert into friendships (family_a, family_b, name_a, name_b) values ($1,$2,'G','S')", [GARCIA, SMITH]));
});

test("only the two friend families can see their link", async () => {
  await linkGarciasAndSmiths();
  assert.equal(await count("sam", "select * from friendships"), 1);
  assert.equal(await count("bob", "select * from friendships"), 1);
  assert.equal(await count("jo", "select * from friendships"), 0);
});

test("friends see 'Away' events as dates only, 'Everything' in full, and never private ones", async () => {
  await linkGarciasAndSmiths();
  await as("ana", "insert into events (family_id, title, notes, start_millis, end_millis, all_day, visibility, emoji) values ($1,'Trip to the US','Flight at 6',10,20,true,'away','✈️'),($1,'Pool party','Bring towels',30,0,false,'full','🎉')", [GARCIA]);
  const seen = await rows("bob", "select * from friend_events(0, 1000)");
  assert.equal(seen.length, 2); // not the private dentist visit
  const away = seen.find((e) => e.visibility === "away");
  assert.equal(away.title, "");
  assert.equal(away.notes, "");
  assert.equal(away.emoji, "");
  assert.equal(away.family_name, "Garcias");
  assert.equal(Number(away.end_millis), 20);
  assert.equal(seen.find((e) => e.visibility === "full").title, "Pool party");
  // Friends still can't read the calendar itself.
  assert.equal(await count("bob", "select * from events"), 0);
  assert.equal(await count("jo", "select * from friend_events(0, 1000)"), 0);
});

test("only a parent unlinks, and then nothing more is shared", async () => {
  await linkGarciasAndSmiths();
  await as("ana", "insert into events (family_id, title, start_millis, visibility) values ($1,'Away',10,'away')", [GARCIA]);
  await denied(as("sam", "select unlink_friend($1)", [SMITH]));
  await as("bob", "select unlink_friend($1)", [GARCIA]);
  assert.equal(await count("bob", "select * from friend_events(0, 1000)"), 0);
  assert.equal(await count("ana", "select * from friendships"), 0);
});

test("codes can't be found by guessing: 10 wrong tries an hour, then locked", async () => {
  for (let i = 0; i < 10; i++) {
    assert.equal((await rows("eve", "select join_family($1,'Eve','CHILD','') as id", ["BAD" + i]))[0].id, null);
  }
  // Even the right code is refused now, so guessing on is pointless.
  await assert.rejects(as("eve", "select join_family('GAR123','Eve','CHILD','')"), /Too many wrong codes/);
  await assert.rejects(as("eve", "select join_shared_event('STAY99')"));
  // Wrong guesses by one person don't lock out anyone else.
  await as("jo", "select join_shared_event('STAY99')");
  // Nobody can see, clear or add to the count themselves.
  await denied(as("eve", "select * from code_attempts"));
  await denied(as("eve", "delete from code_attempts"));
  await denied(as("eve", "select wrong_code($1)", [U.bob]));
  await denied(as("eve", "select check_code_tries($1)", [U.eve]));
});

test("new codes are random and use only easy-to-read letters", async () => {
  const codes = (await db.query("select new_code() as c from generate_series(1, 200)")).rows.map((r) => r.c);
  for (const c of codes) assert.match(c, /^[A-HJ-KM-NP-Z2-9]{6}$/);
  assert.ok(new Set(codes).size > 195);
});

test("texts have size limits, so nobody can fill the database", async () => {
  const huge = "x".repeat(4001);
  await denied(as("ana", "insert into messages (family_id, sender_id, sender_name, text) values ($1,$2,'Ana',$3)", [GARCIA, U.ana, huge]));
  await denied(as("ana", "update events set notes = $2 where id = $1", [E1, huge]));
  await denied(as("ana", "update profiles set name = $2 where id = $1", [U.ana, "x".repeat(81)]));
  // Normal-sized text still works.
  await as("ana", "insert into messages (family_id, sender_id, sender_name, text) values ($1,$2,'Ana',$3)", [GARCIA, U.ana, "x".repeat(4000)]);
});

test("deleting your account removes your data; your family carries on", async () => {
  await as("ana", "select delete_my_account()");
  // Ana's sign-in, profile, membership and messages are gone.
  assert.equal((await db.query("select * from auth.users where id = $1", [U.ana])).rowCount, 0);
  assert.equal((await db.query("select * from profiles where id = $1", [U.ana])).rowCount, 0);
  assert.equal(await count("sam", "select * from members"), 1);
  assert.equal(await count("sam", "select * from messages"), 0);
  assert.equal((await db.query("select * from shared_messages where sender_id = $1", [U.ana])).rowCount, 0);
  // The Garcias go on with Sam, who now owns the family; the calendar is kept.
  assert.equal((await db.query("select owner_id from families where id = $1", [GARCIA])).rows[0].owner_id, U.sam);
  assert.equal(await count("sam", "select * from events"), 1);
  // Other families are untouched.
  assert.equal(await count("bob", "select * from members"), 1);
});

test("the last person to delete their account takes the family with them", async () => {
  await as("jo", "select delete_my_account()");
  assert.equal((await db.query("select * from families where id = $1", [JONES])).rowCount, 0);
  await as("eve", "select delete_my_account()"); // in no family: just the account
  assert.equal((await db.query("select * from auth.users where id = $1", [U.eve])).rowCount, 0);
  await denied(as(null, "select delete_my_account()"));
});
