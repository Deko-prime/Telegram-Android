/**
 * NEXGRAM admin API — Cloudflare Worker + D1.
 * Protect /api/admin/* with Cloudflare Access and configure ACCESS_TEAM_DOMAIN,
 * ACCESS_AUD in Worker secrets/vars. No Telegram login secrets belong here.
 */
const json = (data, status = 200) => new Response(JSON.stringify(data), {
  status, headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" }
});
const fail = (message, status = 400) => json({ error: message }, status);
const b64url = (s) => Uint8Array.from(atob(s.replace(/-/g, "+").replace(/_/g, "/") + "=".repeat((4 - s.length % 4) % 4)), c => c.charCodeAt(0));
async function accessIdentity(request, env) {
  const token = request.headers.get("cf-access-jwt-assertion");
  if (!token || !env.ACCESS_TEAM_DOMAIN || !env.ACCESS_AUD) throw new Error("Access authentication is not configured");
  const [h, p, sig] = token.split(".");
  if (!h || !p || !sig) throw new Error("Invalid Access token");
  const header = JSON.parse(new TextDecoder().decode(b64url(h)));
  const claims = JSON.parse(new TextDecoder().decode(b64url(p)));
  const issuer = `https://${env.ACCESS_TEAM_DOMAIN}`;
  if (claims.iss !== issuer || !Array.isArray(claims.aud) || !claims.aud.includes(env.ACCESS_AUD) || claims.exp <= Date.now()/1000) throw new Error("Access token claims rejected");
  const jwks = await fetch(`${issuer}/cdn-cgi/access/certs`).then(r => r.json());
  const jwk = jwks.keys.find(k => k.kid === header.kid);
  if (!jwk) throw new Error("Unknown Access signing key");
  const key = await crypto.subtle.importKey("jwk", jwk, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["verify"]);
  const ok = await crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, b64url(sig), new TextEncoder().encode(`${h}.${p}`));
  if (!ok) throw new Error("Invalid Access signature");
  const email = String(claims.email || "").toLowerCase();
  const allowed = (env.ADMIN_EMAILS || "").split(",").map(x => x.trim().toLowerCase()).filter(Boolean);
  if (!email || !allowed.includes(email)) throw new Error("Not an authorized NEXGRAM administrator");
  return email;
}
async function audit(db, actor, action, target, details = {}) {
  await db.prepare("INSERT INTO admin_audit (audit_id, actor_user_id, action, target_user_id, details_json) VALUES (?, ?, ?, ?, ?)")
    .bind(crypto.randomUUID(), actor, action, target || null, JSON.stringify(details)).run();
}
async function handle(request, env) {
  const url = new URL(request.url);
  if (url.pathname === "/api/health") return json({ app: "NEXGRAM", status: "ok" });
  if (url.pathname === "/api/nft/collections" && request.method === "GET") {
    const { results } = await env.DB.prepare("SELECT collection_id, title, description FROM nft_collections WHERE is_active = 1 ORDER BY created_at DESC").all();
    return json({ collections: results });
  }
  if (!url.pathname.startsWith("/api/admin/")) return fail("Not found", 404);
  let actor;
  try { actor = await accessIdentity(request, env); } catch (e) { return fail(e.message, 403); }
  const db = env.DB;
  if (url.pathname === "/api/admin/overview" && request.method === "GET") {
    const [users, collections, items, grants] = await Promise.all([
      db.prepare("SELECT COUNT(*) AS count FROM users").first(),
      db.prepare("SELECT COUNT(*) AS count FROM nft_collections").first(),
      db.prepare("SELECT COUNT(*) AS count FROM nft_items").first(),
      db.prepare("SELECT COUNT(*) AS count FROM nft_ownership").first()
    ]);
    return json({ users: users.count, collections: collections.count, nftItems: items.count, ownedNfts: grants.count, admin: actor });
  }
  if (url.pathname === "/api/admin/wallet" && request.method === "GET") {
    const userId = String(url.searchParams.get("telegramUserId") || "").trim();
    if (!/^\\d{5,20}$/.test(userId)) return fail("Enter a valid Telegram numeric user ID");
    const user = await db.prepare("SELECT telegram_user_id, username, display_name FROM users WHERE telegram_user_id = ?").bind(userId).first();
    if (!user) return fail("NEXGRAM user not found", 404);
    const wallet = await db.prepare("SELECT balance_nex, updated_at FROM wallets WHERE telegram_user_id = ?").bind(userId).first();
    const { results: history } = await db.prepare(
      "SELECT ledger_id, from_user_id, to_user_id, amount_nex, fee_nex, operation_type, note, created_at FROM wallet_ledger WHERE from_user_id = ? OR to_user_id = ? ORDER BY created_at DESC LIMIT 30"
    ).bind(userId, userId).all();
    return json({ user, wallet: wallet || { balance_nex: 0, updated_at: null }, history });
  }
  if (url.pathname === "/api/admin/collections" && request.method === "POST") {
    const body = await request.json();
    const title = String(body.title || "").trim();
    const description = String(body.description || "").trim();
    if (!title || title.length > 80 || description.length > 500) return fail("Invalid collection title or description");
    const id = crypto.randomUUID();
    await db.prepare("INSERT INTO nft_collections (collection_id, title, description) VALUES (?, ?, ?)").bind(id, title, description).run();
    await audit(db, actor, "collection.create", null, { collectionId: id, title });
    return json({ collectionId: id }, 201);
  }
  if (url.pathname === "/api/admin/items" && request.method === "POST") {
    const body = await request.json();
    const collectionId = String(body.collectionId || "");
    const title = String(body.title || "").trim();
    const description = String(body.description || "").trim();
    const rarity = String(body.rarity || "common");
    const imageUrl = body.imageUrl ? String(body.imageUrl) : null;
    const supply = body.maxSupply === "" || body.maxSupply == null ? null : Number(body.maxSupply);
    if (!title || title.length > 80 || description.length > 500 || !["common","uncommon","rare","epic","legendary"].includes(rarity) || (imageUrl && (!imageUrl.startsWith("https://") || imageUrl.length > 500)) || (supply !== null && (!Number.isInteger(supply) || supply < 1))) return fail("Invalid NFT item fields");
    const exists = await db.prepare("SELECT 1 FROM nft_collections WHERE collection_id = ? AND is_active = 1").bind(collectionId).first();
    if (!exists) return fail("Collection not found");
    const id = crypto.randomUUID();
    await db.prepare("INSERT INTO nft_items (item_id, collection_id, title, description, rarity, image_url, max_supply) VALUES (?, ?, ?, ?, ?, ?, ?)")
      .bind(id, collectionId, title, description, rarity, imageUrl, supply).run();
    await audit(db, actor, "nft_item.create", null, { itemId: id, collectionId, title, rarity });
    return json({ itemId: id }, 201);
  }
  if (url.pathname === "/api/admin/wallet/grant" && request.method === "POST") {
    const body = await request.json();
    const userId = String(body.telegramUserId || "").trim();
    const amount = Number(body.amountNex);
    const note = String(body.note || "").trim().slice(0, 160);
    if (!/^\d{5,20}$/.test(userId) || !Number.isSafeInteger(amount) || amount < 1 || amount > 1000000) return fail("Invalid user ID or amount");
    const user = await db.prepare("SELECT telegram_user_id FROM users WHERE telegram_user_id = ?").bind(userId).first();
    if (!user) return fail("User must sign in to NEXGRAM before receiving NEX");
    const key = crypto.randomUUID();
    await db.batch([
      db.prepare("INSERT INTO wallets (telegram_user_id, balance_nex) VALUES (?, 0) ON CONFLICT(telegram_user_id) DO NOTHING").bind(userId),
      db.prepare("UPDATE wallets SET balance_nex = balance_nex + ?, updated_at = strftime('%Y-%m-%dT%H:%M:%fZ','now') WHERE telegram_user_id = ?").bind(amount, userId),
      db.prepare("INSERT INTO wallet_ledger (ledger_id, idempotency_key, to_user_id, amount_nex, operation_type, note) VALUES (?, ?, ?, ?, 'grant', ?)").bind(crypto.randomUUID(), key, userId, amount, note || "Admin grant")
    ]);
    await audit(db, actor, "wallet.grant", userId, { amountNex: amount, note });
    return json({ granted: amount, telegramUserId: userId });
  }
  if (url.pathname === "/api/admin/nft/grant" && request.method === "POST") {
    const body = await request.json();
    const userId = String(body.telegramUserId || "").trim();
    const itemId = String(body.itemId || "").trim();
    if (!/^\d{5,20}$/.test(userId) || !itemId) return fail("Invalid user ID or item ID");
    const user = await db.prepare("SELECT 1 FROM users WHERE telegram_user_id = ?").bind(userId).first();
    const item = await db.prepare("SELECT item_id, max_supply FROM nft_items WHERE item_id = ?").bind(itemId).first();
    if (!user || !item) return fail("User or NFT item not found");
    const count = await db.prepare("SELECT COUNT(*) AS count FROM nft_ownership WHERE item_id = ?").bind(itemId).first();
    if (item.max_supply !== null && count.count >= item.max_supply) return fail("NFT supply limit reached", 409);
    const id = crypto.randomUUID();
    await db.prepare("INSERT INTO nft_ownership (ownership_id, item_id, owner_user_id, granted_by_user_id) VALUES (?, ?, ?, NULL)").bind(id, itemId, userId).run();
    await audit(db, actor, "nft.grant", userId, { itemId, ownershipId: id });
    return json({ ownershipId: id, itemId, telegramUserId: userId }, 201);
  }
  return fail("Not found", 404);
}
export default { fetch: (request, env) => handle(request, env).catch(() => fail("Internal server error", 500)) };
