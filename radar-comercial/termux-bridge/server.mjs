import http from "node:http";
import { randomBytes, timingSafeEqual } from "node:crypto";
import makeWASocket, { initAuthCreds } from "@whiskeysockets/baileys";
import pino from "pino";
import QRCode from "qrcode";
import { extractMessageText, isGroupJid } from "./core.mjs";

const HOST = "127.0.0.1";
const PORT = Number(process.env.RADAR_BRIDGE_PORT || 8765);
const API_TOKEN = randomBytes(32).toString("hex");
const logger = pino({ level: "silent" });

const runtime = {
  status: "stopped",
  qr: null,
  pairingCode: null,
  socket: null,
  groups: new Map(),
  selectedGroups: new Set(),
  messages: [],
  startedAt: Date.now(),
  authKeys: new Map(),
  lastError: null,
};

function json(res, statusCode, value) {
  res.writeHead(statusCode, {
    "content-type": "application/json; charset=utf-8",
    "cache-control": "no-store, no-cache, must-revalidate",
    "x-content-type-options": "nosniff",
  });
  res.end(JSON.stringify(value));
}

function authorized(req) {
  const header = req.headers.authorization || "";
  const supplied = header.startsWith("Bearer ") ? header.slice(7) : "";
  const expectedBytes = Buffer.from(API_TOKEN);
  const suppliedBytes = Buffer.from(supplied);
  return suppliedBytes.length === expectedBytes.length &&
    timingSafeEqual(suppliedBytes, expectedBytes);
}

async function readBody(req, limit = 8192) {
  const chunks = [];
  let size = 0;
  for await (const chunk of req) {
    size += chunk.length;
    if (size > limit) throw new Error("request_too_large");
    chunks.push(chunk);
  }
  if (chunks.length === 0) return {};
  return JSON.parse(Buffer.concat(chunks).toString("utf8"));
}

function authStateInMemory() {
  runtime.authKeys.clear();
  const creds = initAuthCreds();
  return {
    creds,
    keys: {
      async get(type, ids) {
        const result = {};
        for (const id of ids) {
          const key = type + ":" + id;
          if (runtime.authKeys.has(key)) result[id] = runtime.authKeys.get(key);
        }
        return result;
      },
      async set(data) {
        for (const [type, entries] of Object.entries(data)) {
          if (!entries || typeof entries !== "object") continue;
          for (const [id, value] of Object.entries(entries)) {
            const key = type + ":" + id;
            if (value === null || typeof value === "undefined") {
              runtime.authKeys.delete(key);
            } else {
              runtime.authKeys.set(key, value);
            }
          }
        }
      },
      async clear() {
        runtime.authKeys.clear();
      },
    },
  };
}

function addGroups(groups) {
  if (!Array.isArray(groups)) return;
  for (const group of groups) {
    const id = group?.id;
    if (!isGroupJid(id)) continue;
    runtime.groups.set(id, {
      id,
      name: String(group.subject || group.name || runtime.groups.get(id)?.name || "Grupo WhatsApp").slice(0, 120),
    });
  }
}

async function refreshGroups() {
  if (!runtime.socket) return;
  try {
    const groups = await runtime.socket.groupFetchAllParticipating();
    for (const [id, meta] of Object.entries(groups || {})) {
      if (!isGroupJid(id)) continue;
      runtime.groups.set(id, {
        id,
        name: String(meta.subject || "Grupo WhatsApp").slice(0, 120),
      });
    }
  } catch {
    // Group discovery is best-effort; the bridge remains connected if it fails.
  }
}

function recordMessages(messages, type) {
  if (!Array.isArray(messages) || type !== "notify") return;
  for (const item of messages) {
    const jid = item?.key?.remoteJid;
    if (!isGroupJid(jid) || !runtime.selectedGroups.has(jid) || item?.key?.fromMe) continue;
    const text = extractMessageText(item.message);
    if (!text) continue;
    const receivedAt = Math.max(
      Date.now(),
      (runtime.messages[runtime.messages.length - 1]?.receivedAt || 0) + 1
    );
    runtime.messages.push({
      id: String(item.key?.id || randomBytes(8).toString("hex")),
      groupJid: jid,
      groupName: runtime.groups.get(jid)?.name || "Grupo WhatsApp",
      senderJid: String(item.key?.participant || ""),
      text,
      timestamp: Number(item.messageTimestamp || Math.floor(Date.now() / 1000)),
      receivedAt,
    });
    if (runtime.messages.length > 150) runtime.messages.splice(0, runtime.messages.length - 150);
  }
}

async function connectWhatsApp() {
  if (runtime.socket && ["connecting", "connected"].includes(runtime.status)) {
    return;
  }

  runtime.status = "connecting";
  runtime.qr = null;
  runtime.pairingCode = null;
  runtime.lastError = null;
  runtime.groups.clear();
  runtime.messages = [];

  const auth = authStateInMemory();
  const socket = makeWASocket({
    auth,
    logger,
    printQRInTerminal: false,
    markOnlineOnConnect: false,
    syncFullHistory: false,
  });
  runtime.socket = socket;

  socket.ev.on("connection.update", (update) => {
    // Ignore late events from a socket that the user has already replaced or logged out.
    if (runtime.socket !== socket) return;
    if (update.qr) {
      runtime.qr = update.qr;
      runtime.status = "awaiting_pairing";
    }
    if (update.connection === "connecting") runtime.status = "connecting";
    if (update.connection === "open") {
      runtime.status = "connected";
      runtime.qr = null;
      runtime.pairingCode = null;
      void refreshGroups();
    }
    if (update.connection === "close") {
      runtime.status = "disconnected";
      runtime.qr = null;
      runtime.pairingCode = null;
      runtime.lastError = "WhatsApp cerró la conexión. Vuelve a emparejar si es necesario.";
      runtime.socket = null;
      runtime.authKeys.clear();
    }
  });

  socket.ev.on("creds.update", (updates) => {
    if (runtime.socket === socket && updates && typeof updates === "object") {
      Object.assign(auth.creds, updates);
    }
  });

  socket.ev.on("chats.upsert", (chats) => {
    if (runtime.socket === socket) addGroups(chats);
  });
  socket.ev.on("chats.set", ({ chats }) => {
    if (runtime.socket === socket) addGroups(chats);
  });
  socket.ev.on("groups.upsert", (groups) => {
    if (runtime.socket === socket) addGroups(groups);
  });
  socket.ev.on("groups.update", (groups) => {
    if (runtime.socket === socket) addGroups(groups);
  });
  socket.ev.on("messages.upsert", ({ messages, type }) => {
    if (runtime.socket === socket) recordMessages(messages, type);
  });
}

async function logoutWhatsApp() {
  const socket = runtime.socket;
  runtime.socket = null;
  runtime.status = "stopped";
  runtime.qr = null;
  runtime.pairingCode = null;
  runtime.selectedGroups.clear();
  runtime.groups.clear();
  runtime.messages = [];
  runtime.authKeys.clear();

  if (socket) {
    try {
      await socket.logout();
    } catch {
      try { socket.end(new Error("User requested logout")); } catch {}
    }
  }
}

const server = http.createServer(async (req, res) => {
  try {
    const url = new URL(req.url || "/", "http://127.0.0.1");

    if (req.method === "GET" && url.pathname === "/health") {
      return json(res, 200, {
        ok: true,
        service: "radar-comercial-whatsapp-local",
        node: process.version,
        arch: process.arch,
        status: runtime.status,
      });
    }

    if (!authorized(req)) {
      return json(res, 401, { error: "unauthorized" });
    }

    if (req.method === "GET" && url.pathname === "/v1/status") {
      return json(res, 200, {
        status: runtime.status,
        qrAvailable: Boolean(runtime.qr),
        pairingCodeAvailable: Boolean(runtime.pairingCode),
        groups: runtime.groups.size,
        selectedGroups: runtime.selectedGroups.size,
        capturedMessages: runtime.messages.length,
        uptimeSeconds: Math.floor((Date.now() - runtime.startedAt) / 1000),
        lastError: runtime.lastError,
        sessionPersistence: "memory-only",
      });
    }

    if (req.method === "POST" && url.pathname === "/v1/connect") {
      await connectWhatsApp();
      return json(res, 202, { accepted: true, status: runtime.status });
    }

    if (req.method === "GET" && url.pathname === "/v1/qr") {
      if (!runtime.qr) return json(res, 404, { error: "qr_not_available" });
      const dataUrl = await QRCode.toDataURL(runtime.qr, {
        errorCorrectionLevel: "M",
        margin: 2,
        width: 320,
      });
      return json(res, 200, { dataUrl });
    }

    if (req.method === "POST" && url.pathname === "/v1/pairing-code") {
      if (!runtime.socket || runtime.status === "stopped") {
        return json(res, 409, { error: "connect_first" });
      }
      const body = await readBody(req);
      const phoneNumber = String(body.phoneNumber || "").replace(/\D/g, "");
      if (!/^\d{8,15}$/.test(phoneNumber)) {
        return json(res, 400, { error: "invalid_phone_number" });
      }
      const code = await runtime.socket.requestPairingCode(phoneNumber);
      runtime.pairingCode = code;
      return json(res, 200, { code });
    }

    if (req.method === "GET" && url.pathname === "/v1/groups") {
      return json(res, 200, {
        groups: [...runtime.groups.values()].map((group) => ({
          ...group,
          selected: runtime.selectedGroups.has(group.id),
        })),
      });
    }

    if (req.method === "POST" && url.pathname === "/v1/groups/selection") {
      const body = await readBody(req);
      if (!Array.isArray(body.groupIds) || body.groupIds.length > 100) {
        return json(res, 400, { error: "invalid_group_ids" });
      }
      const known = new Set(runtime.groups.keys());
      const requested = body.groupIds.filter((id) => typeof id === "string" && known.has(id));
      runtime.selectedGroups = new Set(requested);
      return json(res, 200, {
        selected: [...runtime.selectedGroups],
        ignored: body.groupIds.length - requested.length,
      });
    }

    if (req.method === "GET" && url.pathname === "/v1/messages") {
      const after = Number(url.searchParams.get("after") || 0);
      const messages = runtime.messages.filter((item) => item.receivedAt > after);
      return json(res, 200, { messages });
    }

    if (req.method === "POST" && url.pathname === "/v1/logout") {
      await logoutWhatsApp();
      return json(res, 200, { ok: true, status: runtime.status, sessionErasedFromMemory: true });
    }

    return json(res, 404, { error: "not_found" });
  } catch (error) {
    const message = error instanceof Error ? error.message : "internal_error";
    const status = message === "request_too_large" ? 413 : 400;
    return json(res, status, { error: status === 413 ? message : "invalid_request" });
  }
});

server.listen(PORT, HOST, () => {
  console.log("");
  console.log("RADAR COMERCIAL — CONECTOR LOCAL WHATSAPP (PRUEBA)");
  console.log("Escuchando solo en este teléfono: http://" + HOST + ":" + PORT);
  console.log("Token local para la app (no lo compartas):");
  console.log(API_TOKEN);
  console.log("");
  console.log("Sesión: solo memoria; al cerrar el proceso tendrás que volver a vincular.");
  console.log("Para iniciar: POST /v1/connect. Para desvincular y borrar: POST /v1/logout.");
});

async function shutdown() {
  // Stop the local process without sending a remote logout. Remote unlinking is
  // only performed by the explicit /v1/logout action.
  const socket = runtime.socket;
  runtime.socket = null;
  runtime.authKeys.clear();
  runtime.qr = null;
  runtime.pairingCode = null;
  if (socket) {
    try { socket.end(new Error("Local bridge stopped")); } catch {}
  }
  server.close(() => process.exit(0));
}
process.on("SIGINT", shutdown);
process.on("SIGTERM", shutdown);
