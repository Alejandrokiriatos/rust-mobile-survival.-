export function isGroupJid(jid) {
  return typeof jid === "string" && jid.endsWith("@g.us");
}

export function extractMessageText(rawMessage) {
  let message = rawMessage;
  // Unwrap common WhatsApp message wrappers without attempting to download media.
  for (let i = 0; i < 6 && message; i += 1) {
    if (message.ephemeralMessage?.message) {
      message = message.ephemeralMessage.message;
      continue;
    }
    if (message.viewOnceMessage?.message) {
      message = message.viewOnceMessage.message;
      continue;
    }
    if (message.viewOnceMessageV2?.message) {
      message = message.viewOnceMessageV2.message;
      continue;
    }
    if (message.documentWithCaptionMessage?.message) {
      message = message.documentWithCaptionMessage.message;
      continue;
    }
    break;
  }

  const candidates = [
    message?.conversation,
    message?.extendedTextMessage?.text,
    message?.imageMessage?.caption,
    message?.videoMessage?.caption,
    message?.documentMessage?.caption,
  ];

  const text = candidates.find((value) => typeof value === "string" && value.trim());
  return typeof text === "string" ? text.trim().slice(0, 4000) : "";
}
