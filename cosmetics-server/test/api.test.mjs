// Runs the real worker against an in-memory SQLite database (standing in for D1) and a fake Mojang check.
import { DatabaseSync } from "node:sqlite";
import { readFileSync } from "node:fs";
import worker from "../dist/worker.js";
import * as shop from "../dist/shop.js";
import { createHash } from "node:crypto";

const db = new DatabaseSync(":memory:");
db.exec(readFileSync(new URL("../schema.sql", import.meta.url), "utf8"));
const stmt = (sql) => ({ sql, args: [], bind(...a) { return { ...this, args: a }; },
  async first() { return db.prepare(this.sql).get(...this.args) ?? null; },
  async all() { return { results: db.prepare(this.sql).all(...this.args) }; },
  async run() { db.prepare(this.sql).run(...this.args); return { success: true }; } });
const OWNER = "test-owner-secret";
const env = { DB: { prepare: stmt, async batch(list) { for (const s of list) await s.run(); return []; } },
  OWNER_HASH: createHash("sha256").update(OWNER).digest("hex") };
const joined = new Map(); // serverId -> {name, id}: what "Mojang" knows
globalThis.fetch = async (url) => {
  const u = new URL(url); const j = joined.get(u.searchParams.get("serverId"));
  return j && j.name === u.searchParams.get("username") ? new Response(JSON.stringify(j), { status: 200 }) : new Response(null, { status: 204 });
};
let fails = 0, n = 0;
const check = (ok, what) => { n++; if (!ok) { fails++; console.log("FAIL", what); } };
const call = async (method, path, data, token) => {
  const r = await worker.fetch(new Request("https://x" + path, { method, headers: { "content-type": "application/json", ...(token ? { authorization: "Bearer " + token } : {}) }, body: data ? JSON.stringify(data) : undefined }), env);
  return { status: r.status, body: await r.json() };
};
const UUID = "0123456789abcdef0123456789abcdef", NAME = "Tester";
async function signIn(uuid, name, cheat) {
  const s = await call("POST", "/v1/auth/start", { uuid, name });
  if (!cheat) joined.set(s.body.serverId, { id: uuid, name });
  return call("POST", "/v1/auth/finish", { serverId: s.body.serverId });
}
check((await call("GET", "/v1/health")).body.ok, "health");
check((await signIn(UUID, NAME, true)).status === 401, "sign-in without Mojang join is refused");
const login = await signIn(UUID, NAME);
check(login.status === 200 && /^[0-9a-f]{64}$/.test(login.body.token), "sign-in with Mojang join gives a token");
const T = login.body.token;
check((await call("GET", "/v1/me")).status === 401, "/me needs a token");
check((await call("GET", "/v1/me", null, "f".repeat(64))).status === 401, "a made-up token is refused");
let me = (await call("GET", "/v1/me", null, T)).body;
check(me.points === 0 && me.owned.length === 0, "new player starts empty");
let hb = (await call("POST", "/v1/me/heartbeat", null, T)).body;
check(hb.points === 26 && hb.streak === 1 && hb.notes.length === 1, "first heartbeat: 1 point + daily bonus 25 (" + hb.points + ")");
hb = (await call("POST", "/v1/me/heartbeat", null, T)).body;
check(hb.points === 26, "spamming heartbeats gives nothing extra");
// a not-for-sale item can't be bought; today's shop item can
const day = shop.today(), slot = shop.flashSlot();
const notForSale = shop.ITEMS.find((i) => i.price > 0 && !shop.available(i, day, slot));
db.prepare("UPDATE players SET points = 100000 WHERE uuid = ?").run(UUID);
check((await call("POST", "/v1/me/unlock", { item: notForSale.id }, T)).status === 409, "can't buy what isn't in the shop");
const deal = shop.daily(day)[0];
const before = (await call("GET", "/v1/me", null, T)).body.points;
const u = await call("POST", "/v1/me/unlock", { item: deal.id }, T);
check(u.status === 200 && u.body.owned.includes(deal.id) && before - u.body.points === shop.price(deal, day, slot), "buying the featured deal charges the shop price (" + shop.price(deal, day, slot) + ")");
const bp = shop.bundlePrice(day, (id) => u.body.owned.includes(id));
const b1 = await call("POST", "/v1/me/bundle", null, T);
check(b1.status === 200 && shop.bundle(day).every((i) => b1.body.owned.includes(i.id)) && u.body.points - b1.body.points === bp, "bundle unlocks its items for the bundle price");
check((await call("POST", "/v1/me/bundle", null, T)).status === 409, "can't buy the bundle twice");
// outfits: only owned (or free) items are stored, and others can look them up
// an item you don't own, in a different category from the deal (so it doesn't overwrite it)
const unowned = deal.category === "WINGS" ? "planet" : "seraph";
const unownedCat = deal.category === "WINGS" ? "HATS" : "WINGS";
const o = await call("PUT", "/v1/me/outfit", { outfit: { [unownedCat]: unowned, [deal.category]: deal.id }, show: true }, T);
check(o.body.outfit[deal.category] === deal.id && !Object.values(o.body.outfit).includes(unowned), "outfit keeps owned items and drops unowned ones");
const look = await call("GET", "/v1/outfits?uuids=" + UUID + ",ffffffffffffffffffffffffffffffff,bad");
check(look.body[UUID] && Object.keys(look.body).length === 1, "public lookup returns this player's outfit only");
await call("PUT", "/v1/me/outfit", { outfit: {}, show: false }, T);
check(!(await call("GET", "/v1/outfits?uuids=" + UUID)).body[UUID], "hidden cosmetics are not shown to others");
// import: once, capped
const T2 = (await signIn("fedcba9876543210fedcba9876543210", "Second")).body.token;
const imp = await call("POST", "/v1/me/import", { points: 999999, owned: shop.ITEMS.map((i) => i.id) }, T2);
const worth = imp.body.points + imp.body.owned.reduce((s, id) => s + shop.BY_ID.get(id).price, 0);
check(imp.status === 200 && worth <= 15000 && imp.body.owned.length > 0, "import is capped at 15,000 points of value (" + worth + ")");
check((await call("POST", "/v1/me/import", { points: 5 }, T2)).status === 409, "import works only once");
// owner tools
check((await call("POST", "/v1/admin", { key: "wrong", action: "points_add", uuid: UUID, amount: 5 })).status === 403, "admin refuses a wrong key");
const ad = await call("POST", "/v1/admin", { key: OWNER, action: "points_set", uuid: UUID, amount: 1234 });
check(ad.status === 200 && ad.body.points === 1234, "admin with the owner key can set points");
const ua = await call("POST", "/v1/admin", { key: OWNER, action: "unlock_all", uuid: UUID });
check(ua.body.owned.length === [...shop.ITEMS, ...shop.REMOTE].filter((i) => i.price > 0).length, "admin can unlock everything, downloaded items too");
check((await call("POST", "/v1/auth/logout", null, T)).status === 200 && (await call("GET", "/v1/me", null, T)).status === 401, "logout ends the session");
const snap = (await call("GET", "/v1/shop")).body;
check(snap.daily.length === 6 && snap.weekly.length === 2 && snap.daily[0].off === 40 && snap.flash.off === 50, "shop endpoint lists today's shop");
// ---------------------------------------------------------------- 1.33: downloaded content, limited items, points
{
  const { createPublicKey, verify } = await import("node:crypto");
  const c = await call("GET", "/v1/content");
  const key = createPublicKey({ key: Buffer.from("MCowBQYDK2VwAyEAmmcD1wXU8ZvsO+a0PZ2mzsI1pcpDvg0VloFzFT4ZIaI=", "base64"), format: "der", type: "spki" });
  check(c.status === 200 && verify(null, Buffer.from(c.body.content, "utf8"), key, Buffer.from(c.body.sig, "base64")), "content endpoint serves content signed with the game's key");
  const items = JSON.parse(c.body.content).items;
  check(items.length === 9 && shop.REMOTE.length === 9, "downloaded content has the 8 Winter items plus the Planetary cape (" + items.length + ")");
  const counts = {};
  for (const i of items) counts[i.category] = (counts[i.category] || 0) + 1;
  check(counts.WINGS === 2 && counts.CAPES === 3 && counts.HATS === 1 && counts.AURAS === 1 && counts.COMPANIONS === 2, "2 wings, 3 capes, 1 hat, 1 aura, 2 pets");
  check(shop.ITEMS.every((i) => !i.remote) && !shop.daily(day).some((i) => i.remote), "downloaded items never enter the shop rotation");
  const wings = shop.BY_ID.get("winter_frostbite_wings");
  const realNow = Date.now;
  const T3 = (await signIn("cccccccccccccccccccccccccccccccc", "Buyer")).body.token;
  db.prepare("UPDATE players SET points = 5000 WHERE uuid = ?").run("cccccccccccccccccccccccccccccccc");
  Date.now = () => wings.from + 86400000; // inside the window
  const buy = await call("POST", "/v1/me/unlock", { item: wings.id }, T3);
  check(buy.status === 200 && buy.body.owned.includes(wings.id) && buy.body.points === 5000 - wings.price, "a limited item costs its special price (" + wings.price + ") while it's on sale");
  const wear = await call("PUT", "/v1/me/outfit", { outfit: { WINGS: wings.id }, show: true }, T3);
  check(wear.body.outfit.WINGS === wings.id, "you can wear a limited item you own");
  const crown = shop.BY_ID.get("winter_frost_crown");
  Date.now = () => crown.until + 1000; // after it ended (sign in again: sessions last 30 days)
  const T3b = (await signIn("cccccccccccccccccccccccccccccccc", "Buyer")).body.token;
  const late = await call("POST", "/v1/me/unlock", { item: crown.id }, T3b);
  check(late.status === 409 && /no longer available/.test(late.body.error), "a limited item can't be bought after its end date");
  Date.now = () => crown.from - 1000; // before it starts
  const early = await call("POST", "/v1/me/unlock", { item: crown.id }, T3b);
  check(early.status === 409, "...or before it starts (" + early.status + " " + JSON.stringify(early.body).slice(0, 80) + ")");
  // points: daily bonus grows with the streak, weekly goal after 300 active minutes
  const U4 = "dddddddddddddddddddddddddddddddd";
  const T4 = (await signIn(U4, "Grinder")).body.token;
  let t = Date.UTC(2026, 11, 7, 12); // a Monday
  Date.now = () => t;
  const d1 = await call("POST", "/v1/me/heartbeat", null, T4);
  check(d1.body.notes.some((x) => x.title === "Daily bonus +25"), "day 1 daily bonus is 25");
  for (let k = 2; k <= 8; k++) {
    t += 86400000;
    const r = await call("POST", "/v1/me/heartbeat", null, T4);
    if (k === 8) check(r.body.notes.some((x) => x.title === "Daily bonus +60"), "day 8 daily bonus is 60 (+5 a day)");
    if (k === 7) check(r.body.notes.some((x) => x.title === "7-day streak +200"), "a 7-day streak gives 200");
  }
  db.prepare("UPDATE players SET week_minutes = 299 WHERE uuid = ?").run(U4);
  t += 60000;
  const wk = await call("POST", "/v1/me/heartbeat", null, T4);
  check(wk.body.notes.some((x) => x.title === "Weekly goal +250") && wk.body.weekGoalDone === true, "5 hours in a week gives the weekly bonus");
  t += 60000;
  const again = await call("POST", "/v1/me/heartbeat", null, T4);
  check(!again.body.notes.some((x) => x.title.startsWith("Weekly goal")), "the weekly bonus is paid once a week");
  Date.now = realNow;
  const snap2 = (await call("GET", "/v1/shop")).body;
  check(Array.isArray(snap2.limited), "shop endpoint lists limited items");
}
{ // weekly challenges: only this week's three, not before enough play, paid once
  const CU = "c0ffee00c0ffee00c0ffee00c0ffee00";
  const T = (await signIn(CU, "Challenger")).body.token;
  await call("POST", "/v1/me/heartbeat", null, T);
  const week = Math.floor((Math.floor(Date.now() / 86400000) - 4) / 7);
  const picks = [week, week + 2, week + 4].map((w) => ((w % 7) + 7) % 7);
  const notThisWeek = [0, 1, 2, 3, 4, 5, 6].find((i) => !picks.includes(i));
  check((await call("POST", "/v1/me/challenge", { id: notThisWeek }, T)).status === 400, "a challenge from another week is refused");
  const easy = picks.includes(1) ? 1 : picks.includes(2) ? 2 : null; // needs only a few minutes
  const hard = picks.find((i) => [0, 4, 6].includes(i));
  if (hard !== undefined) check((await call("POST", "/v1/me/challenge", { id: hard }, T)).status === 409, "a long challenge isn't paid after a few minutes");
  if (easy !== null) {
    db.prepare("UPDATE players SET week_id = ?, week_minutes = 10 WHERE uuid = ?").run(week, CU);
    const before = (await call("GET", "/v1/me", null, T)).body.points;
    const c1 = await call("POST", "/v1/me/challenge", { id: easy }, T);
    check(c1.status === 200 && c1.body.points === before + (easy === 1 ? 150 : 200) && c1.body.challenges.includes(easy), "a finished challenge pays once");
    const c2 = await call("POST", "/v1/me/challenge", { id: easy }, T);
    check(c2.status === 200 && c2.body.points === c1.body.points, "claiming again pays nothing");
    check(c1.body.history[0].reason.startsWith("Weekly challenge: "), "challenge shows in history");
  }
}
{ // weekly gift: needs 15 minutes, gives the item once, points if already owned
  const GU = "9f1f7000c0ffee00c0ffee00c0ffee00";
  const T = (await signIn(GU, "Gifted")).body.token;
  await call("POST", "/v1/me/heartbeat", null, T);
  const week = Math.floor((Math.floor(Date.now() / 86400000) - 4) / 7);
  const gifts = ["party_hat", "fox_ears", "fireflies", "beanie", "pet_wisp", "headphones", "bubbles", "cape_checker"];
  const item = gifts[((week % gifts.length) + gifts.length) % gifts.length];
  check((await call("POST", "/v1/me/gift", null, T)).status === 409, "no gift before 15 minutes of play");
  db.prepare("UPDATE players SET week_id = ?, week_minutes = 15 WHERE uuid = ?").run(week, GU);
  const g1 = await call("POST", "/v1/me/gift", null, T);
  check(g1.status === 200 && g1.body.owned.includes(item) && g1.body.gift === true, "the weekly gift is given after 15 minutes");
  const g2 = await call("POST", "/v1/me/gift", null, T);
  check(g2.status === 200 && g2.body.points === g1.body.points && g2.body.notes.length === 0, "the gift is given once a week");
  db.prepare("DELETE FROM gifts WHERE uuid = ?").run(GU);
  const g3 = await call("POST", "/v1/me/gift", null, T);
  check(g3.status === 200 && g3.body.points === g1.body.points + 100, "owners of the gift get 100 points instead");
}
{ // 1.53: cloud backup and short profile codes
  const SU = "5555aaaa5555aaaa5555aaaa5555aaaa", T2 = (await signIn(SU, "Saver")).body.token;
  check((await call("GET", "/v1/me/settings")).status === 401, "settings need a token");
  check((await call("GET", "/v1/me/settings", null, T2)).body.data === null, "no backup at first");
  check((await call("PUT", "/v1/me/settings", { data: "bad data!" }, T2)).status === 400, "a damaged backup is refused");
  check((await call("PUT", "/v1/me/settings", { data: "A".repeat(262145) }, T2)).status === 400, "an oversized backup is refused");
  const put = await call("PUT", "/v1/me/settings", { data: "H4sI_abc-123" }, T2);
  check(put.status === 200 && put.body.updated > 0, "a backup is saved");
  await call("PUT", "/v1/me/settings", { data: "H4sI_newer" }, T2);
  const got = (await call("GET", "/v1/me/settings", null, T2)).body;
  check(got.data === "H4sI_newer" && got.updated > 0, "the newest backup comes back");
  check((await call("GET", "/v1/me/settings", null, T)).body.data !== "H4sI_newer", "backups are per player");
  check((await call("POST", "/v1/me/share", { code: "nope" }, T2)).status === 400, "only profile codes can be shared");
  const sh = await call("POST", "/v1/me/share", { code: "NSPROF1:H4sIabc_-" }, T2);
  check(sh.status === 200 && /^[A-Z2-9]{8}$/.test(sh.body.code), "sharing gives an 8-letter code");
  const back = await call("GET", "/v1/share/" + sh.body.code.toLowerCase());
  check(back.status === 200 && back.body.code === "NSPROF1:H4sIabc_-", "anyone can fetch a shared profile (any case)");
  check((await call("GET", "/v1/share/ZZZZZZZZ")).status === 404, "unknown share codes are 404");
  check((await call("GET", "/v1/share/x'; --")).status === 404, "bad share codes are 404");
  for (let i = 0; i < 22; i++) await call("POST", "/v1/me/share", { code: "NSPROF1:p" + i }, T2);
  check(db.prepare("SELECT COUNT(*) n FROM shares WHERE uuid = ?").get(SU).n === 20, "only the newest 20 shares are kept");
  check((await call("GET", "/v1/share/" + sh.body.code)).status === 404, "the oldest share is gone");
}
{
  // 1.54: friends' servers, join and invite (mutual friends only)
  const A = (await signIn("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", "Alice")).body.token;
  const B = (await signIn("bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb", "Bob")).body.token;
  const C = (await signIn("cccccccccccccccccccccccccccccccc", "Carol")).body.token;
  check((await call("GET", "/v1/me/friends")).status === 401, "friends need a token");
  check((await call("PUT", "/v1/me/friends", { names: "Bob" }, A)).status === 400, "friends must be a list");
  await call("PUT", "/v1/me/friends", { names: ["bob", "Carol", "bad name!", "x".repeat(20)] }, A);
  check(db.prepare("SELECT COUNT(*) n FROM friendlists WHERE uuid = ?").get("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa").n === 2, "bad names are dropped");
  await call("POST", "/v1/me/heartbeat", { server: "play.example.net", address: "play.example.net" }, B);
  check((await call("GET", "/v1/me/friends", null, A)).body.friends.length === 0, "one-way friends see nothing");
  await call("PUT", "/v1/me/friends", { names: ["ALICE"] }, B);
  let fr = (await call("GET", "/v1/me/friends", null, A)).body.friends;
  check(fr.length === 1 && fr[0].name === "Bob" && fr[0].online && fr[0].address === "play.example.net" && !fr[0].uuid, "mutual friends see each other's server");
  await call("POST", "/v1/me/heartbeat", { server: "play.example.net" }, B);
  fr = (await call("GET", "/v1/me/friends", null, A)).body.friends;
  check(fr[0].online && fr[0].address === "", "no address when Bob stops sharing");
  await call("POST", "/v1/me/heartbeat", { address: "evil host; drop" }, B);
  check((await call("GET", "/v1/me/friends", null, A)).body.friends[0].address === "", "bad addresses are not stored");
  db.prepare("UPDATE whereabouts SET ts = 1 WHERE uuid = ?").run("bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb");
  check(!(await call("GET", "/v1/me/friends", null, A)).body.friends[0].online, "friends go offline when heartbeats stop");
  check((await call("POST", "/v1/me/friends/invite", { to: "Carol", address: "192.168.1.5:51234" }, A)).status === 404, "can't invite a one-way friend");
  check((await call("POST", "/v1/me/friends/invite", { to: "Bob", address: "bad;" }, A)).status === 400, "invite needs a valid address");
  check((await call("POST", "/v1/me/friends/invite", { to: "Bob", address: "192.168.1.5:51234" }, A)).status === 200, "invite a mutual friend");
  check((await call("POST", "/v1/me/friends/invite", { to: "Bob", address: "192.168.1.5:51234" }, A)).status === 429, "no invite spam");
  const inv = (await call("POST", "/v1/me/heartbeat", null, B)).body.invites;
  check(inv.length === 1 && inv[0].from === "Alice" && inv[0].address === "192.168.1.5:51234", "the invite arrives with the heartbeat");
  check((await call("GET", "/v1/me/friends", null, B)).body.invites.length === 0, "an invite is delivered once");
  check((await call("GET", "/v1/me/friends", null, C)).body.friends.length === 0, "Carol sees nobody");
}
// Every sign-in runs this clean-up: a full scan of the log used up D1's daily row-read limit and took the server down.
check(/USING.*INDEX signin_log_time/.test(db.prepare("EXPLAIN QUERY PLAN DELETE FROM signin_log WHERE time < ?").all(0)[0].detail), "sign-in log clean-up uses an index");
console.log(fails ? `FAILED ${fails}/${n}` : `api: all ${n} checks passed`);
process.exit(fails ? 1 : 0);
