// Nightshade cosmetics API (Cloudflare Worker + D1).
//
// Players prove they own their Minecraft account the same way joining a server does (Mojang session check), then the
// server keeps their points, unlocks and outfit. Anyone can look up what Nightshade players are wearing, so other
// Nightshade users can draw their cosmetics. The shop rotation is identical to the game's (see shop.js).
import * as shop from "./shop.js";

import CONTENT from "./content.json";

const DAILY = 25;          // first game of the day, on day 1 of a streak...
const DAILY_STEP = 5;      // ...growing this much a day of the streak...
const DAILY_MAX = 60;      // ...up to this
const STREAK = 200;        // every 7-day streak
const WEEKLY_GOAL = 300;   // active minutes in a week (Monday to Sunday, UTC)...
const WEEKLY_BONUS = 250;  // ...for this bonus
const dailyBonus = (streak) => Math.min(DAILY_MAX, DAILY + DAILY_STEP * Math.max(0, streak - 1));
const weekOf = (day) => Math.floor((day - 4) / 7);
// Play together: playing on the same server as another signed-in Nightshade player
const TOGETHER_EVERY = 30;   // minutes together...
const TOGETHER_POINTS = 10;  // ...for this many points...
const TOGETHER_DAY_MAX = 60; // ...up to this a day
const PRESENCE_MS = 150000;  // someone counts as "on that server" if they sent a heartbeat this recently
// Invite a friend: paid once the friend has played this long
const INVITE_MINUTES = 120;
const INVITER_POINTS = 300;
const INVITEE_POINTS = 150;
const INVITES_MAX = 10;      // most invites one player is paid for
const INVITE_WINDOW_DAYS = 7; // a new player can name who invited them during their first week
const isCode = (c) => typeof c === "string" && /^[A-Z0-9_-]{3,24}$/.test(c);
// Weekly challenges: the same pool and pick as the game (cosmetic/Challenges.java). The game tracks progress; the server
// only pays each of this week's three once, and not before the player has played at least `min` minutes that week.
const CHALLENGES = [
  { name: "Play 3 hours on servers", points: 200, min: 180 },
  { name: "Play on 3 different servers", points: 150, min: 3 },
  { name: "Play on 4 different days", points: 200, min: 4 },
  { name: "Walk 10,000 blocks", points: 150, min: 30 },
  { name: "Play 2 hours in singleplayer", points: 150, min: 120 },
  { name: "Play 30 minutes on a server with a friend", points: 200, min: 30 },
  { name: "Play for 1 hour in one go", points: 150, min: 60 },
];
// Weekly free gift: the same list and pick as the game (Challenges.GIFTS). Anyone who plays GIFT_MINUTES that week gets it;
// players who already own it get GIFT_POINTS instead.
const GIFTS = ["party_hat", "fox_ears", "fireflies", "beanie", "pet_wisp", "headphones", "bubbles", "cape_checker"];
const GIFT_MINUTES = 15;
const GIFT_POINTS = 100;
const giftOf = (week) => GIFTS[((week % GIFTS.length) + GIFTS.length) % GIFTS.length];
const challengesOf = (week) => [week, week + 2, week + 4].map((w) => ((w % 7) + 7) % 7);
const IMPORT_CAP = 15000;  // most a one-time import of old local progress can be worth
const SESSION_DAYS = 30;
// Website sign-in: the game (already signed in) asks for a one-time code, you type it on the website
const WEB_ORIGIN = "https://nightshade.vercel.app";
const WEBLINK_MS = 10 * 60000;   // a code works for 10 minutes, once
const WEB_SESSION_DAYS = 7;
const WEB_TRIES = 10;            // wrong codes allowed per address...
const WEB_TRIES_MS = 10 * 60000; // ...in this window
const CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // no 0/O or 1/I
const MAX_LOOKUP = 100;
const SETTINGS_MAX = 262144;  // a settings backup (gzip + base64 from the client), in characters
const SHARE_MAX = 65536;      // a shared profile code, in characters
const SHARES_KEPT = 20;       // newest shared profiles kept per player
const isBlob = (s, max) => typeof s === "string" && s.length > 0 && s.length <= max && /^[A-Za-z0-9_-]+$/.test(s);

// ------------------------------------------------------------------ helpers

const json = (data, status = 200, extra = {}) =>
  new Response(JSON.stringify(data), { status, headers: { "content-type": "application/json", ...extra } });
const err = (status, message) => json({ error: message }, status);

const cleanUuid = (u) => (typeof u === "string" ? u.toLowerCase().replace(/-/g, "") : "");
const isUuid = (u) => /^[0-9a-f]{32}$/.test(u);
const isName = (n) => typeof n === "string" && /^[A-Za-z0-9_]{1,16}$/.test(n);

function randomHex(bytes) {
  const b = new Uint8Array(bytes);
  crypto.getRandomValues(b);
  return [...b].map((x) => x.toString(16).padStart(2, "0")).join("");
}

async function sha256(text) {
  const d = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text));
  return [...new Uint8Array(d)].map((x) => x.toString(16).padStart(2, "0")).join("");
}

function sameText(a, b) {
  if (a.length !== b.length) return false;
  let r = 0;
  for (let i = 0; i < a.length; i++) r |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return r === 0;
}

async function body(request) {
  try {
    return await request.json();
  } catch {
    return {};
  }
}

const utcDay = (now = Date.now()) => Math.floor(now / 86400000);

// ------------------------------------------------------------------ players

async function player(env, uuid) {
  return env.DB.prepare("SELECT * FROM players WHERE uuid = ?").bind(uuid).first();
}

async function owned(env, uuid) {
  const r = await env.DB.prepare("SELECT item FROM owned WHERE uuid = ?").bind(uuid).all();
  return new Set(r.results.map((x) => x.item));
}

async function history(env, uuid, delta, reason) {
  await env.DB.prepare("INSERT INTO history (uuid, ts, delta, reason) VALUES (?, ?, ?, ?)").bind(uuid, Date.now(), delta, reason).run();
}

async function profile(env, uuid) {
  const p = await player(env, uuid);
  const own = await owned(env, uuid);
  const out = await env.DB.prepare("SELECT outfit, show FROM outfits WHERE uuid = ?").bind(uuid).first();
  const h = await env.DB.prepare("SELECT ts, delta, reason FROM history WHERE uuid = ? ORDER BY ts DESC LIMIT 20").bind(uuid).all();
  return {
    uuid,
    name: p.name,
    points: p.points,
    streak: p.streak,
    activeMinutes: p.active_minutes,
    weekMinutes: p.week_id === weekOf(utcDay(Date.now())) ? p.week_minutes : 0,
    weekGoalDone: p.week_id === weekOf(utcDay(Date.now())) && !!p.week_paid,
    imported: !!p.imported,
    owned: [...own],
    outfit: out ? JSON.parse(out.outfit) : {},
    show: out ? !!out.show : true,
    history: h.results,
    challenges: (await env.DB.prepare("SELECT id FROM challenges WHERE uuid = ? AND week = ?").bind(uuid, weekOf(utcDay(Date.now()))).all()).results.map((r) => r.id),
    gift: !!(await env.DB.prepare("SELECT 1 FROM gifts WHERE uuid = ? AND week = ?").bind(uuid, weekOf(utcDay(Date.now()))).first()),
    ...(await socialInfo(env, uuid, p)),
  };
}

/** Invite and play-together status for the profile. */
async function socialInfo(env, uuid, p) {
  const inv = await env.DB.prepare("SELECT inviter, paid FROM invites WHERE uuid = ?").bind(uuid).first();
  let invitedBy = null;
  if (inv) {
    const who = await player(env, inv.inviter);
    invitedBy = who ? who.name : null;
  }
  const mine = await env.DB.prepare("SELECT COUNT(*) AS n, SUM(paid) AS paid FROM invites WHERE inviter = ?").bind(uuid).first();
  const tg = await env.DB.prepare("SELECT minutes, paid FROM together WHERE uuid = ? AND day = ?").bind(uuid, utcDay(Date.now())).first();
  const canBeInvited = !inv && Date.now() - p.created < INVITE_WINDOW_DAYS * 86400000;
  return {
    invitedBy,
    canBeInvited,
    invites: { joined: (mine && mine.n) || 0, paid: (mine && mine.paid) || 0, max: INVITES_MAX },
    togetherToday: tg ? tg.paid : 0,
    togetherMax: TOGETHER_DAY_MAX,
  };
}

/** The signed-in player for a request, or null. */
async function authed(request, env) {
  const auth = request.headers.get("authorization") || "";
  const token = auth.startsWith("Bearer ") ? auth.slice(7).trim() : "";
  if (!/^[0-9a-f]{64}$/.test(token)) return null;
  const row = await env.DB.prepare("SELECT uuid, expires FROM sessions WHERE token_hash = ?").bind(await sha256(token)).first();
  if (!row || row.expires < Date.now()) return null;
  return row.uuid;
}

// ------------------------------------------------------------------ website sign-in

const cors = (origin) => (origin === WEB_ORIGIN
  ? { "access-control-allow-origin": WEB_ORIGIN, "access-control-allow-methods": "GET, POST", "access-control-allow-headers": "authorization, content-type",
      "access-control-max-age": "600", vary: "Origin" }
  : { vary: "Origin" });

function linkCode() {
  const b = new Uint8Array(8);
  crypto.getRandomValues(b);
  return [...b].map((x) => CODE_ALPHABET[x % CODE_ALPHABET.length]).join("");
}

/** From the game: a one-time code to sign in on the website. Replaces any earlier code. */
async function webLink(env, uuid) {
  const code = linkCode();
  await env.DB.prepare("DELETE FROM weblinks WHERE uuid = ? OR expires < ?").bind(uuid, Date.now()).run();
  await env.DB.prepare("INSERT INTO weblinks (code_hash, uuid, expires) VALUES (?, ?, ?)").bind(await sha256("web:" + code), uuid, Date.now() + WEBLINK_MS).run();
  return json({ code, expiresIn: WEBLINK_MS / 1000 });
}

/** What the website shows: read-only. */
async function webProfile(env, uuid) {
  const p = await profile(env, uuid);
  return { name: p.name, uuid: p.uuid, points: p.points, streak: p.streak, activeMinutes: p.activeMinutes, weekMinutes: p.weekMinutes,
    weekGoalDone: p.weekGoalDone, owned: p.owned.length, history: p.history.slice(0, 10), invites: p.invites, invitedBy: p.invitedBy,
    togetherToday: p.togetherToday, togetherMax: p.togetherMax };
}

async function webLogin(request, env, headers) {
  const now = Date.now();
  const who = await sha256("ip:" + (request.headers.get("cf-connecting-ip") || "unknown"));
  await env.DB.prepare("DELETE FROM web_attempts WHERE ts < ?").bind(now - WEB_TRIES_MS).run();
  const tries = await env.DB.prepare("SELECT COUNT(*) AS n FROM web_attempts WHERE who = ?").bind(who).first();
  if (tries && tries.n >= WEB_TRIES) return json({ error: "Too many tries - wait 10 minutes" }, 429, headers);
  const b = await body(request);
  const code = typeof b.code === "string" ? b.code.toUpperCase().replace(/[\s-]/g, "") : "";
  if (!/^[A-Z2-9]{8}$/.test(code)) {
    await env.DB.prepare("INSERT INTO web_attempts (who, ts) VALUES (?, ?)").bind(who, now).run();
    return json({ error: "Codes are 8 letters and numbers" }, 400, headers);
  }
  const hash = await sha256("web:" + code);
  const row = await env.DB.prepare("SELECT uuid, expires FROM weblinks WHERE code_hash = ?").bind(hash).first();
  if (!row || row.expires < now) {
    await env.DB.prepare("INSERT INTO web_attempts (who, ts) VALUES (?, ?)").bind(who, now).run();
    return json({ error: "That code doesn't work - get a new one in the game" }, 400, headers);
  }
  await env.DB.prepare("DELETE FROM weblinks WHERE code_hash = ?").bind(hash).run(); // one use only
  const token = randomHex(32);
  await env.DB.prepare("DELETE FROM websessions WHERE expires < ?").bind(now).run();
  await env.DB.prepare("INSERT INTO websessions (token_hash, uuid, expires) VALUES (?, ?, ?)")
    .bind(await sha256("websess:" + token), row.uuid, now + WEB_SESSION_DAYS * 86400000).run();
  return json({ token, profile: await webProfile(env, row.uuid) }, 200, headers);
}

async function webAuthed(request, env) {
  const auth = request.headers.get("authorization") || "";
  const token = auth.startsWith("Bearer ") ? auth.slice(7).trim() : "";
  if (!/^[0-9a-f]{64}$/.test(token)) return null;
  const hash = await sha256("websess:" + token);
  const row = await env.DB.prepare("SELECT uuid, expires FROM websessions WHERE token_hash = ?").bind(hash).first();
  if (!row || row.expires < Date.now()) return null;
  return { uuid: row.uuid, hash };
}

async function webRoute(request, env, route) {
  const headers = cors(request.headers.get("origin"));
  if (request.method === "OPTIONS") return new Response(null, { status: 204, headers });
  if (route === "POST /v1/web/login") return webLogin(request, env, headers);
  const s = await webAuthed(request, env);
  if (!s) return json({ error: "Sign in first" }, 401, headers);
  if (route === "GET /v1/web/me") return json(await webProfile(env, s.uuid), 200, headers);
  if (route === "POST /v1/web/logout") {
    await env.DB.prepare("DELETE FROM websessions WHERE token_hash = ?").bind(s.hash).run();
    return json({ ok: true }, 200, headers);
  }
  return json({ error: "Not found" }, 404, headers);
}

// ------------------------------------------------------------------ routes

/** Sign-in attempts of the last 7 days (name, step, why it failed), so sign-in problems can be diagnosed. */
async function logSignin(env, name, stage, detail = "") {
  try {
    const now = Date.now();
    await env.DB.prepare("DELETE FROM signin_log WHERE time < ?").bind(now - 7 * 86400000).run();
    await env.DB.prepare("INSERT INTO signin_log (time, name, stage, detail) VALUES (?, ?, ?, ?)").bind(now, String(name).slice(0, 16), stage, String(detail).slice(0, 80)).run();
  } catch (e) {
    // logging must never break sign-in
  }
}

async function authStart(request, env) {
  const b = await body(request);
  const uuid = cleanUuid(b.uuid);
  if (!isUuid(uuid) || !isName(b.name)) return err(400, "uuid and name are required");
  const serverId = randomHex(20);
  await env.DB.prepare("DELETE FROM nonces WHERE expires < ?").bind(Date.now()).run();
  await env.DB.prepare("INSERT INTO nonces (server_id, uuid, name, expires) VALUES (?, ?, ?, ?)")
    .bind(serverId, uuid, b.name, Date.now() + 120000).run();
  await logSignin(env, b.name, "start");
  return json({ serverId });
}

/**
 * Asks Mojang whether this player just joined with serverId. Mojang blocks requests from Cloudflare, so the check goes
 * through the small sign-in helper on Vercel (VERIFY_URL, protected by VERIFY_KEY); without one it asks Mojang directly.
 * Returns Mojang's profile ({id, name}) or null.
 */
let lastVerify = "";
async function hasJoined(env, name, serverId) {
  const q = "username=" + encodeURIComponent(name) + "&serverId=" + encodeURIComponent(serverId);
  if (env.VERIFY_URL && env.VERIFY_KEY) {
    const r = await fetch(env.VERIFY_URL + "?" + q, { headers: { "x-ns-key": env.VERIFY_KEY } });
    lastVerify = "helper " + r.status;
    if (r.status !== 200) return null;
    const j = await r.json();
    lastVerify = "mojang " + (j && j.status);
    return j && j.status === 200 && j.profile ? j.profile : null;
  }
  const r = await fetch("https://sessionserver.mojang.com/session/minecraft/hasJoined?" + q, { headers: { "user-agent": "nightshade-cosmetics/1.0" } });
  return r.status === 200 ? await r.json() : null;
}

async function authFinish(request, env) {
  const b = await body(request);
  const serverId = typeof b.serverId === "string" ? b.serverId : "";
  const n = await env.DB.prepare("SELECT * FROM nonces WHERE server_id = ?").bind(serverId).first();
  if (!n || n.expires < Date.now()) return err(400, "Sign-in expired, try again");
  await env.DB.prepare("DELETE FROM nonces WHERE server_id = ?").bind(serverId).run();
  // Mojang confirms this account just asked to join "serverId" - only the real owner can do that
  const prof = await hasJoined(env, n.name, serverId);
  if (!prof) {
    await logSignin(env, n.name, "refused", lastVerify);
    return err(401, "Could not verify your Minecraft account (only Microsoft accounts can sign in) [" + lastVerify + "]");
  }
  if (cleanUuid(prof.id) !== n.uuid) {
    await logSignin(env, n.name, "refused", "account mismatch");
    return err(401, "Account mismatch");
  }
  await logSignin(env, prof.name, "signed in");
  const now = Date.now();
  await env.DB.prepare(
    "INSERT INTO players (uuid, name, points, streak, last_day, last_beat, active_minutes, imported, created) VALUES (?, ?, 0, 0, 0, 0, 0, 0, ?) " +
      "ON CONFLICT(uuid) DO UPDATE SET name = excluded.name"
  ).bind(n.uuid, prof.name, now).run();
  const token = randomHex(32);
  await env.DB.prepare("DELETE FROM sessions WHERE uuid = ? AND expires < ?").bind(n.uuid, now).run();
  await env.DB.prepare("INSERT INTO sessions (token_hash, uuid, expires) VALUES (?, ?, ?)")
    .bind(await sha256(token), n.uuid, now + SESSION_DAYS * 86400000).run();
  return json({ token, profile: await profile(env, n.uuid) });
}

/** Called once a minute while you actually play: 1 point a minute, plus the daily, streak, together and invite bonuses. */
async function heartbeat(request, env, uuid) {
  const p = await player(env, uuid);
  const now = Date.now();
  const notes = [];
  const b = await body(request);
  // The client sends the server it's on (multiplayer only). Only a hash is kept, never the address itself.
  const server = typeof b.server === "string" && b.server.length > 2 && b.server.length < 260 ? (await sha256("srv:" + b.server.trim().toLowerCase())).slice(0, 32) : "";
  if (server) {
    await env.DB.prepare("INSERT INTO presence (uuid, server, ts) VALUES (?, ?, ?) ON CONFLICT(uuid) DO UPDATE SET server = excluded.server, ts = excluded.ts").bind(uuid, server, now).run();
  } else {
    await env.DB.prepare("DELETE FROM presence WHERE uuid = ?").bind(uuid).run();
  }
  // Where friends can join you: only sent by the client when you allow it, and only ever shown to mutual friends.
  await env.DB.prepare("INSERT INTO whereabouts (uuid, address, ts) VALUES (?, ?, ?) ON CONFLICT(uuid) DO UPDATE SET address = excluded.address, ts = excluded.ts")
    .bind(uuid, cleanAddress(b.address), now).run();
  let countedMinute = false;
  let points = p.points, streak = p.streak, lastDay = p.last_day, active = p.active_minutes, lastBeat = p.last_beat;
  const day = utcDay(now), week = weekOf(day);
  let weekId = p.week_id, weekMinutes = p.week_minutes, weekPaid = p.week_paid;
  if (weekId !== week) {
    weekId = week;
    weekMinutes = 0;
    weekPaid = 0;
  }
  if (now - lastBeat >= 55000) { // at most one point a minute, however often this is called
    points += 1;
    active += 1;
    weekMinutes += 1;
    lastBeat = now;
    countedMinute = true;
    if (!weekPaid && weekMinutes >= WEEKLY_GOAL) {
      weekPaid = 1;
      points += WEEKLY_BONUS;
      notes.push({ title: "Weekly goal +" + WEEKLY_BONUS, text: "You played 5 hours this week" });
      await history(env, uuid, WEEKLY_BONUS, "Weekly goal: 5 hours played");
    }
  }
  if (day !== lastDay) {
    streak = lastDay === day - 1 ? streak + 1 : 1;
    lastDay = day;
    const bonus = dailyBonus(streak);
    points += bonus;
    notes.push({ title: "Daily bonus +" + bonus, text: "Day " + streak + " streak" });
    await history(env, uuid, bonus, "Daily bonus (day " + streak + ")");
    if (streak % 7 === 0) {
      points += STREAK;
      notes.push({ title: "7-day streak +" + STREAK, text: "Keep it going!" });
      await history(env, uuid, STREAK, "7-day streak");
    }
  }
  if (countedMinute && server) {
    points += await together(env, uuid, server, day, now, notes);
  }
  await env.DB.prepare("UPDATE players SET points = ?, streak = ?, last_day = ?, last_beat = ?, active_minutes = ?, week_id = ?, week_minutes = ?, week_paid = ? WHERE uuid = ?")
    .bind(points, streak, lastDay, lastBeat, active, weekId, weekMinutes, weekPaid, uuid).run();
  if (countedMinute && active >= INVITE_MINUTES) {
    points += await payInvite(env, uuid, notes);
  }
  return json({ points, streak, activeMinutes: active, weekMinutes, weekGoalDone: !!weekPaid, notes, invites: await takeInvites(env, uuid, now) });
}

// ------------------------------------------------------------------ friends: where they play, join and invite

const FRIENDS_MAX = 200;
const INVITE_MS = 600000;      // an invite is good for 10 minutes
const INVITE_AGAIN_MS = 30000; // and the same friend can't be invited again sooner than this
const nameKey = (n) => (typeof n === "string" && /^[A-Za-z0-9_]{1,16}$/.test(n.trim()) ? n.trim().toLowerCase() : "");
const cleanAddress = (a) => (typeof a === "string" && /^[A-Za-z0-9.\-_:\[\]]{3,255}$/.test(a.trim()) ? a.trim() : "");

/** The client keeps the friends list; the server only needs the names, to tell who's mutual. */
async function putFriends(request, env, uuid) {
  const b = await body(request);
  if (!Array.isArray(b.names)) return err(400, "names must be a list");
  const keys = [...new Set(b.names.map(nameKey).filter(Boolean))].slice(0, FRIENDS_MAX);
  await env.DB.batch([env.DB.prepare("DELETE FROM friendlists WHERE uuid = ?").bind(uuid),
    ...keys.map((k) => env.DB.prepare("INSERT OR IGNORE INTO friendlists (uuid, name_key) VALUES (?, ?)").bind(uuid, k))]);
  return getFriends(env, uuid);
}

/** Your friends who also have you as a friend, with the server they're on if they share it. */
async function mutualFriends(env, uuid, now) {
  const me = await player(env, uuid);
  const r = await env.DB.prepare(`SELECT p.uuid, p.name, w.address, w.ts FROM friendlists f
      JOIN players p ON lower(p.name) = f.name_key
      JOIN friendlists back ON back.uuid = p.uuid AND back.name_key = ?
      LEFT JOIN whereabouts w ON w.uuid = p.uuid
      WHERE f.uuid = ? AND p.uuid <> ?`).bind(me.name.toLowerCase(), uuid, uuid).all();
  return r.results.map((x) => {
    const online = !!x.ts && x.ts > now - PRESENCE_MS;
    return { uuid: x.uuid, name: x.name, online, address: online ? x.address || "" : "" };
  });
}

async function getFriends(env, uuid) {
  const now = Date.now();
  const friends = (await mutualFriends(env, uuid, now)).map(({ uuid: _, ...f }) => f);
  return json({ friends, invites: await takeInvites(env, uuid, now) });
}

/** Ask a mutual friend to join you. */
async function inviteFriend(request, env, uuid) {
  const b = await body(request);
  const to = nameKey(b.to), address = cleanAddress(b.address);
  if (!to || !address) return err(400, "Pick a friend and a server");
  const now = Date.now();
  const friend = (await mutualFriends(env, uuid, now)).find((f) => f.name.toLowerCase() === to);
  if (!friend) return err(404, "You can only invite friends who added you back");
  const me = await player(env, uuid);
  const last = await env.DB.prepare("SELECT ts FROM friend_invites WHERE to_uuid = ? AND from_name = ?").bind(friend.uuid, me.name).first();
  if (last && now - last.ts < INVITE_AGAIN_MS) return err(429, "You just invited " + friend.name);
  await env.DB.prepare("INSERT INTO friend_invites (to_uuid, from_name, address, ts) VALUES (?, ?, ?, ?) ON CONFLICT(to_uuid, from_name) DO UPDATE SET address = excluded.address, ts = excluded.ts")
    .bind(friend.uuid, me.name, address, now).run();
  return json({ ok: true, online: friend.online });
}

/** Invites waiting for this player; each is handed out once. */
async function takeInvites(env, uuid, now) {
  const r = await env.DB.prepare("SELECT from_name, address, ts FROM friend_invites WHERE to_uuid = ? AND ts > ? ORDER BY ts").bind(uuid, now - INVITE_MS).all();
  await env.DB.prepare("DELETE FROM friend_invites WHERE to_uuid = ? AND ts <= ?").bind(uuid, now).run();
  return r.results.map((x) => ({ from: x.from_name, address: x.address, ts: x.ts }));
}

/** One minute played: if another signed-in Nightshade player is on the same server, it counts toward the together bonus. */
async function together(env, uuid, server, day, now, notes) {
  const other = await env.DB.prepare("SELECT uuid FROM presence WHERE server = ? AND uuid <> ? AND ts > ? LIMIT 1").bind(server, uuid, now - PRESENCE_MS).first();
  if (!other) return 0;
  const row = await env.DB.prepare("SELECT minutes, paid FROM together WHERE uuid = ? AND day = ?").bind(uuid, day).first();
  const minutes = (row ? row.minutes : 0) + 1;
  let paid = row ? row.paid : 0, gained = 0;
  if (minutes % TOGETHER_EVERY === 0 && paid + TOGETHER_POINTS <= TOGETHER_DAY_MAX) {
    gained = TOGETHER_POINTS;
    paid += gained;
    notes.push({ title: "Playing together +" + gained, text: "On a server with another Nightshade player" });
    await history(env, uuid, gained, "Played together with another Nightshade player");
  }
  await env.DB.prepare("INSERT INTO together (uuid, day, minutes, paid) VALUES (?, ?, ?, ?) ON CONFLICT(uuid, day) DO UPDATE SET minutes = excluded.minutes, paid = excluded.paid")
    .bind(uuid, day, minutes, paid).run();
  return gained;
}

/** The invited player has now played long enough: pay both of them (once). Returns this player's share. */
async function payInvite(env, uuid, notes) {
  const inv = await env.DB.prepare("SELECT inviter, paid FROM invites WHERE uuid = ?").bind(uuid).first();
  if (!inv || inv.paid) return 0;
  const count = await env.DB.prepare("SELECT COUNT(*) AS n FROM invites WHERE inviter = ? AND paid = 1").bind(inv.inviter).first();
  const me = await player(env, uuid);
  await env.DB.prepare("UPDATE invites SET paid = 1 WHERE uuid = ?").bind(uuid).run();
  await env.DB.prepare("UPDATE players SET points = points + ? WHERE uuid = ?").bind(INVITEE_POINTS, uuid).run();
  await history(env, uuid, INVITEE_POINTS, "Invited by a friend: 2 hours played");
  notes.push({ title: "Friend invite +" + INVITEE_POINTS, text: "Thanks for playing 2 hours!" });
  if (((count && count.n) || 0) < INVITES_MAX) {
    await env.DB.prepare("UPDATE players SET points = points + ? WHERE uuid = ?").bind(INVITER_POINTS, inv.inviter).run();
    await history(env, inv.inviter, INVITER_POINTS, "Your friend " + me.name + " played 2 hours");
  }
  return INVITEE_POINTS;
}

/** A new player names who invited them (once, during their first week). */
async function setInviter(request, env, uuid) {
  const b = await body(request);
  if (!isName(b.name)) return err(400, "Type the Minecraft name of the player who invited you");
  const p = await player(env, uuid);
  if (await env.DB.prepare("SELECT 1 FROM invites WHERE uuid = ?").bind(uuid).first()) return err(409, "You already said who invited you");
  if (Date.now() - p.created >= INVITE_WINDOW_DAYS * 86400000) return err(409, "Only new players can say who invited them (first 7 days)");
  const who = await env.DB.prepare("SELECT uuid, name, created FROM players WHERE name = ? COLLATE NOCASE").bind(b.name).first();
  if (!who) return err(404, b.name + " hasn't signed in to Nightshade yet");
  if (who.uuid === uuid) return err(400, "You can't invite yourself");
  if (who.created >= p.created) return err(409, b.name + " joined after you, so they can't have invited you");
  if (await env.DB.prepare("SELECT 1 FROM invites WHERE uuid = ? AND inviter = ?").bind(who.uuid, uuid).first()) return err(409, "You invited " + who.name + ", so they can't have invited you");
  await env.DB.prepare("INSERT INTO invites (uuid, inviter, created, paid) VALUES (?, ?, ?, 0)").bind(uuid, who.uuid, Date.now()).run();
  const notes = [];
  if (p.active_minutes >= INVITE_MINUTES) await payInvite(env, uuid, notes);
  return json({ ...(await profile(env, uuid)), notes });
}

/** Redeem a code posted by the owner (once per player, before it expires). */
async function redeem(request, env, uuid) {
  const b = await body(request);
  const code = typeof b.code === "string" ? b.code.trim().toUpperCase() : "";
  if (!isCode(code)) return err(400, "That isn't a valid code");
  const c = await env.DB.prepare("SELECT * FROM codes WHERE code = ?").bind(code).first();
  if (!c) return err(404, "That code doesn't exist");
  if (c.expires < Date.now()) return err(410, "That code has expired");
  if (await env.DB.prepare("SELECT 1 FROM redeemed WHERE code = ? AND uuid = ?").bind(code, uuid).first()) return err(409, "You already used this code");
  await env.DB.batch([
    env.DB.prepare("INSERT INTO redeemed (code, uuid, ts) VALUES (?, ?, ?)").bind(code, uuid, Date.now()),
    env.DB.prepare("UPDATE players SET points = points + ? WHERE uuid = ?").bind(c.points, uuid),
  ]);
  await history(env, uuid, c.points, "Code " + code);
  return json({ ...(await profile(env, uuid)), notes: [{ title: "Code " + code + " +" + c.points, text: "Points added" }] });
}

/** Pay one of this week's challenges, once. */
async function claimChallenge(request, env, uuid) {
  const b = await body(request);
  const week = weekOf(utcDay(Date.now()));
  const id = b.id;
  if (!Number.isInteger(id) || !challengesOf(week).includes(id)) return err(400, "That isn't one of this week's challenges");
  if (await env.DB.prepare("SELECT 1 FROM challenges WHERE uuid = ? AND week = ? AND id = ?").bind(uuid, week, id).first()) return json({ ...(await profile(env, uuid)), notes: [] });
  const p = await player(env, uuid);
  const c = CHALLENGES[id];
  if ((p.week_id === week ? p.week_minutes : 0) < c.min) return err(409, "Play a bit more this week first");
  await env.DB.batch([
    env.DB.prepare("INSERT INTO challenges (uuid, week, id) VALUES (?, ?, ?)").bind(uuid, week, id),
    env.DB.prepare("UPDATE players SET points = points + ? WHERE uuid = ?").bind(c.points, uuid),
  ]);
  await history(env, uuid, c.points, "Weekly challenge: " + c.name);
  return json({ ...(await profile(env, uuid)), notes: [{ title: "Challenge done +" + c.points, text: c.name }] });
}

/** This week's free gift, once, after GIFT_MINUTES of play. */
async function claimGift(env, uuid) {
  const week = weekOf(utcDay(Date.now()));
  if (await env.DB.prepare("SELECT 1 FROM gifts WHERE uuid = ? AND week = ?").bind(uuid, week).first()) return json({ ...(await profile(env, uuid)), notes: [] });
  const p = await player(env, uuid);
  if ((p.week_id === week ? p.week_minutes : 0) < GIFT_MINUTES) return err(409, "Play a bit more this week first");
  const item = shop.BY_ID.get(giftOf(week));
  if (!item) return err(404, "No gift this week");
  const have = (await owned(env, uuid)).has(item.id);
  await env.DB.batch([
    env.DB.prepare("INSERT INTO gifts (uuid, week, item) VALUES (?, ?, ?)").bind(uuid, week, item.id),
    have
      ? env.DB.prepare("UPDATE players SET points = points + ? WHERE uuid = ?").bind(GIFT_POINTS, uuid)
      : env.DB.prepare("INSERT OR IGNORE INTO owned (uuid, item) VALUES (?, ?)").bind(uuid, item.id),
  ]);
  await history(env, uuid, have ? GIFT_POINTS : 0, "Weekly gift: " + item.name + (have ? " (already yours)" : ""));
  const note = have
    ? { title: "Weekly gift +" + GIFT_POINTS, text: "You already have " + item.name + ", so here are points instead" }
    : { title: "Free weekly gift", text: item.name + " is yours to keep - find it in the Wardrobe" };
  return json({ ...(await profile(env, uuid)), notes: [note] });
}

async function unlock(request, env, uuid) {
  const b = await body(request);
  const item = shop.BY_ID.get(b.item);
  if (!item) return err(400, "Unknown item");
  const own = await owned(env, uuid);
  if (item.price === 0 || own.has(item.id)) return json(await profile(env, uuid));
  const now = Date.now(), day = shop.today(now), slot = shop.flashSlot(now);
  if (!shop.available(item, day, slot, now)) return err(409, item.remote && item.until ? "This limited item is no longer available" : "Not in the shop right now");
  const cost = shop.price(item, day, slot);
  const p = await player(env, uuid);
  if (p.points < cost) return err(409, "Not enough points");
  await env.DB.batch([
    env.DB.prepare("UPDATE players SET points = points - ? WHERE uuid = ?").bind(cost, uuid),
    env.DB.prepare("INSERT OR IGNORE INTO owned (uuid, item) VALUES (?, ?)").bind(uuid, item.id),
  ]);
  const off = shop.discount(item, day, slot);
  await history(env, uuid, -cost, "Unlocked " + item.name + (off ? " (" + off + "% off)" : ""));
  return json(await profile(env, uuid));
}

async function buyBundle(env, uuid) {
  const own = await owned(env, uuid);
  const day = shop.today();
  const items = shop.bundle(day);
  if (!items.length || items.every((i) => own.has(i.id))) return err(409, "You already own this bundle");
  const cost = shop.bundlePrice(day, (id) => own.has(id));
  const p = await player(env, uuid);
  if (p.points < cost) return err(409, "Not enough points");
  await env.DB.batch([
    env.DB.prepare("UPDATE players SET points = points - ? WHERE uuid = ?").bind(cost, uuid),
    ...items.map((i) => env.DB.prepare("INSERT OR IGNORE INTO owned (uuid, item) VALUES (?, ?)").bind(uuid, i.id)),
  ]);
  await history(env, uuid, -cost, "Unlocked the weekly bundle (" + shop.BUNDLE_DISCOUNT + "% off)");
  return json(await profile(env, uuid));
}

async function setOutfit(request, env, uuid) {
  const b = await body(request);
  const own = await owned(env, uuid);
  const outfit = {};
  for (const [cat, id] of Object.entries(b.outfit || {})) {
    const item = shop.BY_ID.get(id);
    if (!item || item.category !== cat) continue;
    if (item.price !== 0 && !own.has(id)) continue; // you can only wear what you own
    outfit[cat] = id;
  }
  const show = b.show === undefined ? 1 : b.show ? 1 : 0;
  await env.DB.prepare("INSERT INTO outfits (uuid, outfit, show, updated) VALUES (?, ?, ?, ?) " +
      "ON CONFLICT(uuid) DO UPDATE SET outfit = excluded.outfit, show = excluded.show, updated = excluded.updated")
    .bind(uuid, JSON.stringify(outfit), show, Date.now()).run();
  return json({ outfit, show: !!show });
}

/** Cloud backup of your settings: one blob per player, opaque to the server. */
async function getSettings(env, uuid) {
  const row = await env.DB.prepare("SELECT data, updated FROM settings WHERE uuid = ?").bind(uuid).first();
  return json(row ? { data: row.data, updated: row.updated } : { data: null, updated: 0 });
}

async function putSettings(request, env, uuid) {
  const b = await body(request);
  if (!isBlob(b.data, SETTINGS_MAX)) return err(400, "That backup is too big or damaged");
  const now = Date.now();
  await env.DB.prepare("INSERT INTO settings (uuid, data, updated) VALUES (?, ?, ?) " +
      "ON CONFLICT(uuid) DO UPDATE SET data = excluded.data, updated = excluded.updated").bind(uuid, b.data, now).run();
  return json({ ok: true, updated: now });
}

/** Stores a profile code (NSPROF1:...) under a short code anyone can fetch. Keeps your newest SHARES_KEPT. */
async function shareProfile(request, env, uuid) {
  const b = await body(request);
  const code = typeof b.code === "string" && b.code.startsWith("NSPROF1:") ? b.code.slice(8) : null;
  if (!isBlob(code, SHARE_MAX)) return err(400, "That profile is too big or damaged");
  let short = linkCode();
  for (let i = 0; i < 5 && await env.DB.prepare("SELECT 1 FROM shares WHERE code = ?").bind(short).first(); i++) short = linkCode();
  await env.DB.prepare("INSERT INTO shares (code, uuid, data, created) VALUES (?, ?, ?, ?)").bind(short, uuid, "NSPROF1:" + code, Date.now()).run();
  await env.DB.prepare("DELETE FROM shares WHERE uuid = ? AND code NOT IN (SELECT code FROM shares WHERE uuid = ? ORDER BY created DESC, rowid DESC LIMIT ?)")
    .bind(uuid, uuid, SHARES_KEPT).run();
  return json({ code: short });
}

async function getShared(code, env) {
  if (!/^[A-Z0-9]{8}$/.test(code)) return err(404, "No profile with that code");
  const row = await env.DB.prepare("SELECT data FROM shares WHERE code = ?").bind(code).first();
  return row ? json({ code: row.data }) : err(404, "No profile with that code");
}

/** Moves your old local progress over once, worth at most IMPORT_CAP points in total (cheapest items first). */
async function importLocal(request, env, uuid) {
  const p = await player(env, uuid);
  if (p.imported) return err(409, "Already imported");
  const b = await body(request);
  let budget = IMPORT_CAP;
  const items = [...new Set(Array.isArray(b.owned) ? b.owned : [])]
    .map((id) => shop.BY_ID.get(id)).filter((i) => i && i.price > 0).sort((a, c) => a.price - c.price);
  const take = [];
  for (const i of items) {
    if (i.price > budget) break;
    take.push(i);
    budget -= i.price;
  }
  const pts = Math.max(0, Math.min(budget, Math.floor(Number(b.points) || 0)));
  await env.DB.batch([
    env.DB.prepare("UPDATE players SET points = points + ?, imported = 1 WHERE uuid = ?").bind(pts, uuid),
    ...take.map((i) => env.DB.prepare("INSERT OR IGNORE INTO owned (uuid, item) VALUES (?, ?)").bind(uuid, i.id)),
  ]);
  await history(env, uuid, pts, "Moved over from this computer (" + take.length + " items)");
  return json({ ...(await profile(env, uuid)), importedItems: take.length, importedPoints: pts });
}

/** Public: what these players are wearing (only Nightshade players who show their cosmetics). */
async function lookup(url, env) {
  const uuids = [...new Set((url.searchParams.get("uuids") || "").split(",").map(cleanUuid).filter(isUuid))].slice(0, MAX_LOOKUP);
  if (!uuids.length) return json({});
  const marks = uuids.map(() => "?").join(",");
  const r = await env.DB.prepare(`SELECT uuid, outfit FROM outfits WHERE show = 1 AND uuid IN (${marks})`).bind(...uuids).all();
  const out = {};
  for (const row of r.results) out[row.uuid] = JSON.parse(row.outfit);
  return json(out, 200, { "cache-control": "public, max-age=60" });
}

/** Owner tools: the owner key (checked against its SHA-256, like the game does) instead of a password. */
async function admin(request, env) {
  const b = await body(request);
  if (typeof b.key !== "string" || !env.OWNER_HASH || !sameText(await sha256(b.key.trim()), env.OWNER_HASH)) return err(403, "Not allowed");
  if (b.action === "code_create") {
    const code = typeof b.code === "string" ? b.code.trim().toUpperCase() : "";
    const pts = Math.floor(Number(b.amount) || 0), days = Number(b.days) || 7;
    if (!isCode(code) || pts < 1 || pts > 5000 || days <= 0 || days > 365) return err(400, "code (3-24 letters/digits), amount (1-5000) and days (up to 365) are needed");
    const expires = Date.now() + Math.round(days * 86400000);
    await env.DB.prepare("INSERT INTO codes (code, points, expires, created) VALUES (?, ?, ?, ?) ON CONFLICT(code) DO UPDATE SET points = excluded.points, expires = excluded.expires")
      .bind(code, pts, expires, Date.now()).run();
    return json({ code, points: pts, expires });
  }
  if (b.action === "code_list") {
    const r = await env.DB.prepare("SELECT c.code, c.points, c.expires, (SELECT COUNT(*) FROM redeemed r WHERE r.code = c.code) AS used FROM codes c ORDER BY c.created DESC LIMIT 50").all();
    return json({ codes: r.results });
  }
  if (b.action === "code_end") {
    const code = typeof b.code === "string" ? b.code.trim().toUpperCase() : "";
    await env.DB.prepare("UPDATE codes SET expires = ? WHERE code = ?").bind(Date.now() - 1, code).run();
    return json({ code, ended: true });
  }
  let uuid = cleanUuid(b.uuid);
  if (!isUuid(uuid) && isName(b.name)) { // look a player up by their Minecraft name
    const row = await env.DB.prepare("SELECT uuid FROM players WHERE name = ? COLLATE NOCASE").bind(b.name).first();
    uuid = row ? row.uuid : "";
  }
  if (b.action === "show" && isUuid(uuid) && (await player(env, uuid))) return json(await profile(env, uuid));
  if (!isUuid(uuid) || !(await player(env, uuid))) return err(404, "That player hasn't signed in yet");
  const n = Math.floor(Number(b.amount) || 0);
  if (b.action === "points_add") {
    await env.DB.prepare("UPDATE players SET points = MAX(0, points + ?) WHERE uuid = ?").bind(n, uuid).run();
    await history(env, uuid, n, "Owner gift");
  } else if (b.action === "points_set") {
    await env.DB.prepare("UPDATE players SET points = ? WHERE uuid = ?").bind(Math.max(0, n), uuid).run();
    await history(env, uuid, 0, "Owner set points to " + Math.max(0, n));
  } else if (b.action === "give_item" || b.action === "take_item") {
    const item = shop.BY_ID.get(b.item);
    if (!item) return err(400, "Unknown item");
    if (b.action === "give_item") {
      await env.DB.prepare("INSERT OR IGNORE INTO owned (uuid, item) VALUES (?, ?)").bind(uuid, item.id).run();
      await history(env, uuid, 0, "Owner gift: " + item.name);
    } else {
      await env.DB.prepare("DELETE FROM owned WHERE uuid = ? AND item = ?").bind(uuid, item.id).run();
      await history(env, uuid, 0, "Owner took back " + item.name);
    }
  } else if (b.action === "unlock_all") {
    await env.DB.batch([...shop.ITEMS, ...shop.REMOTE].filter((i) => i.price > 0).map((i) => env.DB.prepare("INSERT OR IGNORE INTO owned (uuid, item) VALUES (?, ?)").bind(uuid, i.id)));
    await history(env, uuid, 0, "Owner unlocked everything");
  } else {
    return err(400, "Unknown action");
  }
  return json(await profile(env, uuid));
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const route = request.method + " " + url.pathname;
    try {
      if (url.pathname.startsWith("/v1/web/")) return await webRoute(request, env, route);
      if (request.method === "GET" && url.pathname.startsWith("/v1/share/")) return await getShared(url.pathname.slice(10).toUpperCase(), env);
      switch (route) {
        case "GET /": case "GET /v1/health":
          return json({ ok: true, service: "nightshade-cosmetics", items: shop.ITEMS.length });
        case "GET /v1/shop":
          return json(shop.snapshot(), 200, { "cache-control": "public, max-age=30" });
        case "GET /v1/content":
          return json(CONTENT, 200, { "cache-control": "public, max-age=300" });
        case "GET /v1/outfits":
          return lookup(url, env);
        case "POST /v1/auth/start":
          return authStart(request, env);
        case "POST /v1/auth/finish":
          return authFinish(request, env);
        case "POST /v1/admin":
          return admin(request, env);
      }
      const uuid = await authed(request, env);
      if (!uuid) return err(401, "Sign in first");
      switch (route) {
        case "GET /v1/me": return json(await profile(env, uuid));
        case "POST /v1/me/heartbeat": return heartbeat(request, env, uuid);
        case "POST /v1/me/invite": return setInviter(request, env, uuid);
        case "POST /v1/me/redeem": return redeem(request, env, uuid);
        case "POST /v1/me/unlock": return unlock(request, env, uuid);
        case "POST /v1/me/challenge": return claimChallenge(request, env, uuid);
        case "POST /v1/me/gift": return claimGift(env, uuid);
        case "POST /v1/me/bundle": return buyBundle(env, uuid);
        case "PUT /v1/me/outfit": return setOutfit(request, env, uuid);
        case "POST /v1/me/import": return importLocal(request, env, uuid);
        case "POST /v1/me/weblink": return webLink(env, uuid);
        case "GET /v1/me/settings": return getSettings(env, uuid);
        case "PUT /v1/me/settings": return putSettings(request, env, uuid);
        case "POST /v1/me/share": return shareProfile(request, env, uuid);
        case "GET /v1/me/friends": return getFriends(env, uuid);
        case "PUT /v1/me/friends": return putFriends(request, env, uuid);
        case "POST /v1/me/friends/invite": return inviteFriend(request, env, uuid);
        case "POST /v1/auth/logout":
          await env.DB.prepare("DELETE FROM sessions WHERE uuid = ?").bind(uuid).run();
          return json({ ok: true });
      }
      return err(404, "Not found");
    } catch (e) {
      return err(500, "Server error");
    }
  },
};
