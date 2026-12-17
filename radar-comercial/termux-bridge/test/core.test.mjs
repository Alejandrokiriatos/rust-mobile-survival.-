import test from "node:test";
import assert from "node:assert/strict";
import { extractMessageText, isGroupJid } from "../core.mjs";

test("identifies group JIDs only", () => {
  assert.equal(isGroupJid("12345@g.us"), true);
  assert.equal(isGroupJid("12345@s.whatsapp.net"), false);
  assert.equal(isGroupJid(undefined), false);
});

test("extracts simple text and ignores empty messages", () => {
  assert.equal(extractMessageText({ conversation: "  Vendo varilla  " }), "Vendo varilla");
  assert.equal(extractMessageText({ extendedTextMessage: { text: "Compro azúcar" } }), "Compro azúcar");
  assert.equal(extractMessageText({ imageMessage: { caption: "Hay cemento" } }), "Hay cemento");
  assert.equal(extractMessageText({ imageMessage: {} }), "");
});

test("unwraps ephemeral messages and caps text at 4000 chars", () => {
  assert.equal(
    extractMessageText({ ephemeralMessage: { message: { conversation: "Oferta" } } }),
    "Oferta"
  );
  assert.equal(
    extractMessageText({ conversation: "x".repeat(4100) }).length,
    4000
  );
});
