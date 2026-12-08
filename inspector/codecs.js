(function (root, factory) {
  if (typeof module === "object" && module.exports) {
    module.exports = factory();
  } else {
    root.HordeInspectorCodecs = factory();
  }
})(typeof globalThis !== "undefined" ? globalThis : this, function () {
  "use strict";

  const HORNDOGCOP_INSPECTOR_BASE_URL = "https://horndogcop.github.io/HordeSlop-Studio/inspector/";
  const ARTBOT_BASE_URL = "https://artbot.site/create";
  const STABLE_UI_BASE_URL = "https://aqualxx.github.io/stable-ui/";
  const AI_HORDE_STUDIO_URL = "https://aihorde.net/generate/image";
  const STUDIO_LINK_VERSION = 1;
  const STUDIO_LINK_MAX_PARAM_CHARS = 4096;
  const MAX_SHARE_PARAM_CHARS = 16384;
  const MAX_UNPACKED_BYTES = 32768;

  const BASE64_FRIENDLY_KEYS = new Set(["share", "request", "params", "create", "data", "json", "r"]);

  const STRIPPED_AI_HORDE_TOP_KEYS = new Set([
    "source_image",
    "source_mask",
    "extra_source_images",
    "source_processing",
    "generation_response",
    "raw_request_metadata",
    "generator",
    "request_id",
    "generation_id",
    "model",
    "style",
    "styleId",
    "styleid",
    "overridesStyleLoras",
  ]);

  // --- LZ-String (URI-safe subset matching lzstring-kotlin / ArtBot) ---
  const KEY_STR_URI_SAFE = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+-$";
  const baseReverseDic = {};
  function getBaseValue(alphabet, character) {
    if (!baseReverseDic[alphabet]) {
      baseReverseDic[alphabet] = {};
      for (let i = 0; i < alphabet.length; i++) {
        baseReverseDic[alphabet][alphabet.charAt(i)] = i;
      }
    }
    return baseReverseDic[alphabet][character];
  }

  function _compress(uncompressed, bitsPerChar, getCharFromInt) {
    if (uncompressed == null) return "";
    let i, value;
    const context_dictionary = {};
    const context_dictionaryToCreate = {};
    let context_c = "";
    let context_wc = "";
    let context_w = "";
    let context_enlargeIn = 2;
    let context_dictSize = 3;
    let context_numBits = 2;
    const context_data = [];
    let context_data_val = 0;
    let context_data_position = 0;

    for (let ii = 0; ii < uncompressed.length; ii += 1) {
      context_c = uncompressed.charAt(ii);
      if (!Object.prototype.hasOwnProperty.call(context_dictionary, context_c)) {
        context_dictionary[context_c] = context_dictSize++;
        context_dictionaryToCreate[context_c] = true;
      }
      context_wc = context_w + context_c;
      if (Object.prototype.hasOwnProperty.call(context_dictionary, context_wc)) {
        context_w = context_wc;
      } else {
        if (Object.prototype.hasOwnProperty.call(context_dictionaryToCreate, context_w)) {
          if (context_w.charCodeAt(0) < 256) {
            for (i = 0; i < context_numBits; i++) {
              context_data_val = context_data_val << 1;
              if (context_data_position === bitsPerChar - 1) {
                context_data_position = 0;
                context_data.push(getCharFromInt(context_data_val));
                context_data_val = 0;
              } else {
                context_data_position++;
              }
            }
            value = context_w.charCodeAt(0);
            for (i = 0; i < 8; i++) {
              context_data_val = (context_data_val << 1) | (value & 1);
              if (context_data_position === bitsPerChar - 1) {
                context_data_position = 0;
                context_data.push(getCharFromInt(context_data_val));
                context_data_val = 0;
              } else {
                context_data_position++;
              }
              value = value >> 1;
            }
          } else {
            value = 1;
            for (i = 0; i < context_numBits; i++) {
              context_data_val = (context_data_val << 1) | value;
              if (context_data_position === bitsPerChar - 1) {
                context_data_position = 0;
                context_data.push(getCharFromInt(context_data_val));
                context_data_val = 0;
              } else {
                context_data_position++;
              }
              value = 0;
            }
            value = context_w.charCodeAt(0);
            for (i = 0; i < 16; i++) {
              context_data_val = (context_data_val << 1) | (value & 1);
              if (context_data_position === bitsPerChar - 1) {
                context_data_position = 0;
                context_data.push(getCharFromInt(context_data_val));
                context_data_val = 0;
              } else {
                context_data_position++;
              }
              value = value >> 1;
            }
          }
          context_enlargeIn--;
          if (context_enlargeIn === 0) {
            context_enlargeIn = Math.pow(2, context_numBits);
            context_numBits++;
          }
          delete context_dictionaryToCreate[context_w];
        } else {
          value = context_dictionary[context_w];
          for (i = 0; i < context_numBits; i++) {
            context_data_val = (context_data_val << 1) | (value & 1);
            if (context_data_position === bitsPerChar - 1) {
              context_data_position = 0;
              context_data.push(getCharFromInt(context_data_val));
              context_data_val = 0;
            } else {
              context_data_position++;
            }
            value = value >> 1;
          }
        }
        context_enlargeIn--;
        if (context_enlargeIn === 0) {
          context_enlargeIn = Math.pow(2, context_numBits);
          context_numBits++;
        }
        context_dictionary[context_wc] = context_dictSize++;
        context_w = String(context_c);
      }
    }

    if (context_w !== "") {
      if (Object.prototype.hasOwnProperty.call(context_dictionaryToCreate, context_w)) {
        if (context_w.charCodeAt(0) < 256) {
          for (i = 0; i < context_numBits; i++) {
            context_data_val = context_data_val << 1;
            if (context_data_position === bitsPerChar - 1) {
              context_data_position = 0;
              context_data.push(getCharFromInt(context_data_val));
              context_data_val = 0;
            } else {
              context_data_position++;
            }
          }
          value = context_w.charCodeAt(0);
          for (i = 0; i < 8; i++) {
            context_data_val = (context_data_val << 1) | (value & 1);
            if (context_data_position === bitsPerChar - 1) {
              context_data_position = 0;
              context_data.push(getCharFromInt(context_data_val));
              context_data_val = 0;
            } else {
              context_data_position++;
            }
            value = value >> 1;
          }
        } else {
          value = 1;
          for (i = 0; i < context_numBits; i++) {
            context_data_val = (context_data_val << 1) | value;
            if (context_data_position === bitsPerChar - 1) {
              context_data_position = 0;
              context_data.push(getCharFromInt(context_data_val));
              context_data_val = 0;
            } else {
              context_data_position++;
            }
            value = 0;
          }
          value = context_w.charCodeAt(0);
          for (i = 0; i < 16; i++) {
            context_data_val = (context_data_val << 1) | (value & 1);
            if (context_data_position === bitsPerChar - 1) {
              context_data_position = 0;
              context_data.push(getCharFromInt(context_data_val));
              context_data_val = 0;
            } else {
              context_data_position++;
            }
            value = value >> 1;
          }
        }
        context_enlargeIn--;
        if (context_enlargeIn === 0) {
          context_enlargeIn = Math.pow(2, context_numBits);
          context_numBits++;
        }
        delete context_dictionaryToCreate[context_w];
      } else {
        value = context_dictionary[context_w];
        for (i = 0; i < context_numBits; i++) {
          context_data_val = (context_data_val << 1) | (value & 1);
          if (context_data_position === bitsPerChar - 1) {
            context_data_position = 0;
            context_data.push(getCharFromInt(context_data_val));
            context_data_val = 0;
          } else {
            context_data_position++;
          }
          value = value >> 1;
        }
      }
      context_enlargeIn--;
      if (context_enlargeIn === 0) {
        context_enlargeIn = Math.pow(2, context_numBits);
        context_numBits++;
      }
    }

    value = 2;
    for (i = 0; i < context_numBits; i++) {
      context_data_val = (context_data_val << 1) | (value & 1);
      if (context_data_position === bitsPerChar - 1) {
        context_data_position = 0;
        context_data.push(getCharFromInt(context_data_val));
        context_data_val = 0;
      } else {
        context_data_position++;
      }
      value = value >> 1;
    }

    while (true) {
      context_data_val = context_data_val << 1;
      if (context_data_position === bitsPerChar - 1) {
        context_data.push(getCharFromInt(context_data_val));
        break;
      } else {
        context_data_position++;
      }
    }
    return context_data.join("");
  }

  function _decompress(length, resetValue, getNextValue) {
    const dictionary = [];
    let next;
    let enlargeIn = 4;
    let dictSize = 4;
    let numBits = 3;
    let entry = "";
    const result = [];
    let i;
    let w;
    let bits, resb, maxpower, power;
    let c;
    const data = { val: getNextValue(0), position: resetValue, index: 1 };

    for (i = 0; i < 3; i += 1) {
      dictionary[i] = i;
    }

    bits = 0;
    maxpower = Math.pow(2, 2);
    power = 1;
    while (power !== maxpower) {
      resb = data.val & data.position;
      data.position >>= 1;
      if (data.position === 0) {
        data.position = resetValue;
        data.val = getNextValue(data.index++);
      }
      bits |= (resb > 0 ? 1 : 0) * power;
      power <<= 1;
    }

    switch ((next = bits)) {
      case 0:
        bits = 0;
        maxpower = Math.pow(2, 8);
        power = 1;
        while (power !== maxpower) {
          resb = data.val & data.position;
          data.position >>= 1;
          if (data.position === 0) {
            data.position = resetValue;
            data.val = getNextValue(data.index++);
          }
          bits |= (resb > 0 ? 1 : 0) * power;
          power <<= 1;
        }
        c = String.fromCharCode(bits);
        break;
      case 1:
        bits = 0;
        maxpower = Math.pow(2, 16);
        power = 1;
        while (power !== maxpower) {
          resb = data.val & data.position;
          data.position >>= 1;
          if (data.position === 0) {
            data.position = resetValue;
            data.val = getNextValue(data.index++);
          }
          bits |= (resb > 0 ? 1 : 0) * power;
          power <<= 1;
        }
        c = String.fromCharCode(bits);
        break;
      case 2:
        return "";
    }
    dictionary[3] = c;
    w = c;
    result.push(c);
    while (true) {
      if (data.index > length) {
        return "";
      }
      bits = 0;
      maxpower = Math.pow(2, numBits);
      power = 1;
      while (power !== maxpower) {
        resb = data.val & data.position;
        data.position >>= 1;
        if (data.position === 0) {
          data.position = resetValue;
          data.val = getNextValue(data.index++);
        }
        bits |= (resb > 0 ? 1 : 0) * power;
        power <<= 1;
      }

      switch ((c = bits)) {
        case 0:
          bits = 0;
          maxpower = Math.pow(2, 8);
          power = 1;
          while (power !== maxpower) {
            resb = data.val & data.position;
            data.position >>= 1;
            if (data.position === 0) {
              data.position = resetValue;
              data.val = getNextValue(data.index++);
            }
            bits |= (resb > 0 ? 1 : 0) * power;
            power <<= 1;
          }
          dictionary[dictSize++] = String.fromCharCode(bits);
          c = dictSize - 1;
          enlargeIn--;
          break;
        case 1:
          bits = 0;
          maxpower = Math.pow(2, 16);
          power = 1;
          while (power !== maxpower) {
            resb = data.val & data.position;
            data.position >>= 1;
            if (data.position === 0) {
              data.position = resetValue;
              data.val = getNextValue(data.index++);
            }
            bits |= (resb > 0 ? 1 : 0) * power;
            power <<= 1;
          }
          dictionary[dictSize++] = String.fromCharCode(bits);
          c = dictSize - 1;
          enlargeIn--;
          break;
        case 2:
          return result.join("");
      }

      if (enlargeIn === 0) {
        enlargeIn = Math.pow(2, numBits);
        numBits++;
      }

      if (dictionary[c]) {
        entry = dictionary[c];
      } else {
        if (c === dictSize) {
          entry = w + w.charAt(0);
        } else {
          return null;
        }
      }
      result.push(entry);
      dictionary[dictSize++] = w + entry.charAt(0);
      enlargeIn--;
      w = entry;
      if (enlargeIn === 0) {
        enlargeIn = Math.pow(2, numBits);
        numBits++;
      }
    }
  }

  const LZString = {
    compressToEncodedURIComponent(input) {
      if (input == null) return "";
      return _compress(input, 6, (a) => KEY_STR_URI_SAFE.charAt(a));
    },
    decompressFromEncodedURIComponent(input) {
      if (input == null) return "";
      if (input === "") return null;
      const normalized = input.replace(/ /g, "+");
      return _decompress(normalized.length, 32, (index) =>
        getBaseValue(KEY_STR_URI_SAFE, normalized.charAt(index))
      );
    },
  };

  // --- Base64 / UTF-8 / Deflate helpers ---
  const textEncoder = new TextEncoder();
  const textDecoder = new TextDecoder("utf-8", { fatal: true });

  function encodeBase64(bytes, urlSafe = false, padding = true) {
    let bin = "";
    for (let i = 0; i < bytes.length; i++) {
      bin += String.fromCharCode(bytes[i]);
    }
    let b64 = btoa(bin);
    if (urlSafe) {
      b64 = b64.replace(/\+/g, "-").replace(/\//g, "_");
    }
    if (!padding) {
      b64 = b64.replace(/=+$/, "");
    }
    return b64;
  }

  function decodeBase64Strict(text, { allowStandard = true, allowUrlSafe = true, allowPadding = true, allowUnpadded = true } = {}) {
    if (!text) return null;
    let sawStd = false;
    let sawUrl = false;
    let firstPad = -1;
    for (let i = 0; i < text.length; i++) {
      const ch = text[i];
      if (ch === "=") {
        if (!allowPadding) return null;
        if (firstPad === -1) firstPad = i;
      } else {
        if (firstPad !== -1) return null;
        if ((ch >= "A" && ch <= "Z") || (ch >= "a" && ch <= "z") || (ch >= "0" && ch <= "9")) {
          // ok
        } else if (ch === "+" || ch === "/") {
          if (!allowStandard) return null;
          sawStd = true;
        } else if (ch === "-" || ch === "_") {
          if (!allowUrlSafe) return null;
          sawUrl = true;
        } else {
          return null;
        }
      }
    }
    if (sawStd && sawUrl) return null;
    if (firstPad === -1 && !allowUnpadded && text.length % 4 !== 0) return null;
    let normalized = text.replace(/-/g, "+").replace(/_/g, "/");
    while (normalized.length % 4 !== 0) {
      if (!allowUnpadded) return null;
      normalized += "=";
    }
    try {
      const bin = atob(normalized);
      const out = new Uint8Array(bin.length);
      for (let i = 0; i < bin.length; i++) {
        out[i] = bin.charCodeAt(i);
      }
      return out;
    } catch {
      return null;
    }
  }

  async function runWebStreamTransform(streamCtor, format, inputBytes, maxOutputBytes = MAX_UNPACKED_BYTES) {
    if (typeof streamCtor !== "function") {
      throw new Error("CompressionStream/DecompressionStream is not supported in this browser.");
    }
    const stream = new streamCtor(format);
    const writer = stream.writable.getWriter();
    const writePromise = (async () => {
      try {
        await writer.write(inputBytes);
        await writer.close();
      } catch {
        // Ignore writer rejection; reader side surfaces stream errors cleanly.
      }
    })();
    const reader = stream.readable.getReader();
    const chunks = [];
    let total = 0;
    try {
      while (true) {
        const { value, done } = await reader.read();
        if (done) break;
        if (value) {
          total += value.byteLength;
          if (total > maxOutputBytes) {
            await reader.cancel().catch(() => {});
            throw new Error("Decompressed payload exceeds safety limit.");
          }
          chunks.push(value);
        }
      }
    } finally {
      await writePromise;
    }
    const out = new Uint8Array(total);
    let offset = 0;
    for (const chunk of chunks) {
      out.set(chunk, offset);
      offset += chunk.byteLength;
    }
    return out;
  }

  async function deflateRaw(bytes) {
    return runWebStreamTransform(globalThis.CompressionStream, "deflate-raw", bytes, 1024 * 1024);
  }

  async function inflateDeflateBytes(bytes) {
    if (!bytes || !bytes.length) return null;
    for (const fmt of ["deflate-raw", "deflate"]) {
      try {
        const out = await runWebStreamTransform(globalThis.DecompressionStream, fmt, bytes, MAX_UNPACKED_BYTES);
        if (out && out.length > 0) return out;
      } catch {
        // try next wrapper
      }
    }
    return null;
  }

  function percentDecode(str, decodePlusAsSpace = true) {
    const input = decodePlusAsSpace ? str.replace(/\+/g, " ") : str;
    try {
      return decodeURIComponent(input);
    } catch {
      return input;
    }
  }

  function encodeUriComponentStrict(value) {
    return encodeURIComponent(value)
      .replace(/!/g, "%21")
      .replace(/'/g, "%27")
      .replace(/\(/g, "%28")
      .replace(/\)/g, "%29")
      .replace(/~/g, "~");
  }

  function collectQueryPairs(rawQuery, outParams) {
    if (!rawQuery) return;
    const pairs = rawQuery.split("&");
    for (const pair of pairs) {
      if (!pair) continue;
      const eq = pair.indexOf("=");
      if (eq < 0) continue;
      const rawKey = pair.slice(0, eq);
      const rawVal = pair.slice(eq + 1);
      const key = percentDecode(rawKey, true).trim();
      if (!key) continue;
      const decodePlus = !BASE64_FRIENDLY_KEYS.has(key.toLowerCase());
      const val = percentDecode(rawVal, decodePlus);
      outParams[key] = val;
    }
  }

  function parseFragmentParameters(rawFragment, outParams) {
    if (!rawFragment) return;
    let trimmed = rawFragment.trim();
    const qIdx = trimmed.indexOf("?");
    if (qIdx >= 0) {
      trimmed = trimmed.slice(qIdx + 1);
    } else if (trimmed.startsWith("/")) {
      const idx = trimmed.indexOf("=");
      if (idx < 0) return;
    }
    if (trimmed.includes("=")) {
      collectQueryPairs(trimmed, outParams);
    }
  }

  function unescapeLeadingBrace(input) {
    let cur = input.trim();
    for (let i = 0; i < 3; i++) {
      if (/^%(?:7b|257b)/i.test(cur)) {
        const next = percentDecode(cur, false).trim();
        if (next === cur) break;
        cur = next;
      } else {
        break;
      }
    }
    return cur;
  }

  function parseJsonObjectIfValid(text) {
    if (!text || !text.startsWith("{")) return null;
    try {
      const parsed = JSON.parse(text);
      return parsed && typeof parsed === "object" && !Array.isArray(parsed) ? parsed : null;
    } catch {
      return null;
    }
  }

  function decodeBase64Candidate(trimmed) {
    const direct = decodeBase64Strict(trimmed);
    if (direct) return direct;
    if (trimmed.includes("%")) {
      const unescaped = percentDecode(trimmed, false).trim();
      if (unescaped !== trimmed) return decodeBase64Strict(unescaped);
    }
    return null;
  }

  function looksLikeQueryString(text) {
    if (!text.includes("=")) return false;
    for (let i = 0; i < text.length; i++) {
      const code = text.charCodeAt(i);
      if (code < 0x20 && code !== 9 && code !== 10 && code !== 13) return false;
    }
    return true;
  }

  function decodeLzStringJsonObject(candidate) {
    const variants = [candidate];
    if (candidate.includes("%")) {
      const dec = percentDecode(candidate, false).trim();
      if (dec !== candidate) variants.push(dec);
    }
    for (const token of variants) {
      if (!token || token.length > MAX_SHARE_PARAM_CHARS) continue;
      if (!/^[A-Za-z0-9+\-$]+$/.test(token)) continue;
      try {
        const decompressed = LZString.decompressFromEncodedURIComponent(token);
        if (!decompressed || decompressed.length > MAX_UNPACKED_BYTES) continue;
        const parsed = parseJsonObjectIfValid(decompressed.trim());
        if (parsed && ("prompt" in parsed || "params" in parsed)) {
          return parsed;
        }
      } catch {
        // ignore invalid LZString token
      }
    }
    return null;
  }

  async function decodeSharePayload(candidate) {
    const trimmed = (candidate || "").trim();
    if (!trimmed || trimmed.length > MAX_SHARE_PARAM_CHARS) return null;

    const directJson = parseJsonObjectIfValid(unescapeLeadingBrace(trimmed));
    if (directJson) return { kind: "json", json: directJson };

    const bytes = decodeBase64Candidate(trimmed);
    if (bytes) {
      try {
        const decodedStr = textDecoder.decode(bytes).trim();
        const plainJson = parseJsonObjectIfValid(unescapeLeadingBrace(decodedStr));
        if (plainJson) return { kind: "json", json: plainJson };
      } catch {
        // not plain UTF-8
      }

      const inflated = await inflateDeflateBytes(bytes);
      if (inflated) {
        try {
          const text = textDecoder.decode(inflated).trim();
          const inflatedJson = parseJsonObjectIfValid(unescapeLeadingBrace(text));
          if (inflatedJson) return { kind: "json", json: inflatedJson };
          if (looksLikeQueryString(text)) return { kind: "query", queryString: text };
        } catch {
          // ignore
        }
      }
    }

    const lzJson = decodeLzStringJsonObject(trimmed);
    if (lzJson) return { kind: "json", json: lzJson };
    return null;
  }

  async function decodeJsonObject(candidate) {
    const trimmed = (candidate || "").trim();
    if (!trimmed || trimmed.length > MAX_SHARE_PARAM_CHARS) return null;
    const direct = parseJsonObjectIfValid(unescapeLeadingBrace(trimmed));
    if (direct) return direct;
    const bytes = decodeBase64Candidate(trimmed);
    if (bytes) {
      try {
        const plainJson = parseJsonObjectIfValid(unescapeLeadingBrace(textDecoder.decode(bytes).trim()));
        if (plainJson) return plainJson;
      } catch {}
      const inflated = await inflateDeflateBytes(bytes);
      if (inflated) {
        try {
          const inflatedJson = parseJsonObjectIfValid(unescapeLeadingBrace(textDecoder.decode(inflated).trim()));
          if (inflatedJson) return inflatedJson;
        } catch {}
      }
    }
    return decodeLzStringJsonObject(trimmed);
  }

  async function unpackStudioRequest(packed) {
    if (!packed || packed.length > STUDIO_LINK_MAX_PARAM_CHARS) return null;
    const bytes = decodeBase64Strict(packed, { allowStandard: false, allowUrlSafe: true, allowPadding: false, allowUnpadded: true });
    if (!bytes) return null;
    const inflated = await inflateDeflateBytes(bytes);
    if (!inflated || inflated.length > MAX_UNPACKED_BYTES) return null;
    let root;
    try {
      root = JSON.parse(textDecoder.decode(inflated));
    } catch {
      return null;
    }
    if (!root || typeof root !== "object" || root.v !== STUDIO_LINK_VERSION) return null;
    const rawRequest = root.request;
    if (!rawRequest || typeof rawRequest !== "object" || Array.isArray(rawRequest)) return null;
    const styleId = typeof (root.styleId ?? root.styleid) === "string" ? (root.styleId ?? root.styleid).trim() : "";
    const style = typeof root.style === "string" ? root.style.trim() : "";
    const styleKey = styleId ? `native:${styleId}` : (style ? `curated:${style}` : null);
    const overridesStyleLoras = root.overridesStyleLoras === true;
    return { request: rawRequest, styleKey, overridesStyleLoras };
  }

  async function readStudioLink(params) {
    const get = (k) => params[k] ?? null;
    const packed = get("r");
    const unpacked = packed && packed.trim() ? await unpackStudioRequest(packed.trim()) : null;
    const model = (get("model") || "").trim();
    const style = (get("style") || "").trim();
    const styleId = ((get("styleid") || get("styleId")) || "").trim();
    const givenTitle = (get("title") || "").trim();
    const title = givenTitle && givenTitle.length <= STUDIO_LINK_MAX_PARAM_CHARS ? givenTitle : null;
    const named = styleId ? `native:${styleId}` : (style ? `curated:${style}` : null);

    if (unpacked) {
      const req = { ...unpacked.request };
      if (model) req.models = [model];
      const finalStyleKey = named || unpacked.styleKey;
      const overrides = unpacked.overridesStyleLoras === true && !!unpacked.styleKey && (!named || named === unpacked.styleKey)
        ? true
        : null;
      return {
        request: req,
        styleKey: finalStyleKey,
        overridesStyleLoras: overrides,
        kind: "full",
        title,
      };
    }
    if (!model && !named) return null;
    const simpleReq = {};
    if (model) simpleReq.models = [model];
    return {
      request: simpleReq,
      styleKey: named,
      overridesStyleLoras: null,
      kind: "simple",
      title,
    };
  }

  function looksLikeArtBotPayload(obj) {
    if (!obj || typeof obj !== "object") return false;
    if (Array.isArray(obj.params) && obj.params[0] === "v1") return true;
    if ("clipskip" in obj || "negative" in obj) return true;
    if ("sampler" in obj && "cfg_scale" in obj) return true;
    if (Array.isArray(obj.loras)) {
      return obj.loras.some((l) => l && typeof l === "object" && "strength" in l);
    }
    return false;
  }

  function normalizeModelParam(raw) {
    if (!raw) return null;
    const t = String(raw).trim();
    if (!t) return null;
    if (t.startsWith("[")) {
      try {
        const arr = JSON.parse(t);
        if (Array.isArray(arr) && arr.length > 0 && typeof arr[0] === "string") {
          return arr[0].trim() || null;
        }
      } catch {}
    }
    return t;
  }

  function splitPrompt(raw) {
    const trimmed = String(raw || "").trim();
    if (!trimmed) return { prompt: "", negativePrompt: "" };
    const idx = trimmed.indexOf("###");
    if (idx >= 0) {
      return {
        prompt: trimmed.slice(0, idx).trim(),
        negativePrompt: trimmed.slice(idx + 3).trim(),
      };
    }
    return { prompt: trimmed, negativePrompt: "" };
  }

  function combinePrompt(prompt, negativePrompt) {
    const pos = String(prompt || "").trim();
    const neg = String(negativePrompt || "").trim();
    if (pos && neg) return `${pos} ### ${neg}`;
    if (pos) return pos;
    if (neg) return `### ${neg}`;
    return "";
  }

  function toIntOrNull(val) {
    if (val === null || val === undefined || val === "") return null;
    const n = Number(val);
    return Number.isInteger(n) ? n : (Number.isFinite(n) ? Math.trunc(n) : null);
  }

  function toFloatOrNull(val) {
    if (val === null || val === undefined || val === "") return null;
    const n = Number(val);
    return Number.isFinite(n) ? n : null;
  }

  function toBoolOrNull(val) {
    if (typeof val === "boolean") return val;
    if (typeof val === "string") {
      const lc = val.trim().toLowerCase();
      if (lc === "true" || lc === "1") return true;
      if (lc === "false" || lc === "0") return false;
    }
    return null;
  }

  function parsePostProcessing(raw) {
    if (Array.isArray(raw)) {
      return raw.map((x) => String(x || "").trim()).filter(Boolean);
    }
    if (typeof raw === "string") {
      const t = raw.trim();
      if (!t) return [];
      if (t.startsWith("[")) {
        try {
          const arr = JSON.parse(t);
          if (Array.isArray(arr)) return arr.map((x) => String(x || "").trim()).filter(Boolean);
        } catch {}
      }
      return t.split(",").map((x) => x.trim()).filter(Boolean);
    }
    return [];
  }

  function buildNormalizedRequestPayload(state, { forShareLink = false } = {}) {
    const baseRaw = state.rawRequestObject && typeof state.rawRequestObject === "object"
      ? structuredClone(state.rawRequestObject)
      : {};
    const rawParams = baseRaw.params && typeof baseRaw.params === "object" && !Array.isArray(baseRaw.params)
      ? { ...baseRaw.params }
      : {};

    if (forShareLink) {
      for (const k of STRIPPED_AI_HORDE_TOP_KEYS) {
        delete baseRaw[k];
      }
    } else {
      delete baseRaw.model;
      delete baseRaw.style;
      delete baseRaw.styleId;
      delete baseRaw.styleid;
      delete baseRaw.overridesStyleLoras;
    }

    delete baseRaw.negative_prompt;
    delete baseRaw.negative;
    delete baseRaw.uc;
    delete rawParams.negative_prompt;
    delete rawParams.negative;

    const combinedPrompt = combinePrompt(state.prompt, state.negativePrompt);
    if (combinedPrompt) {
      baseRaw.prompt = combinedPrompt;
    } else {
      delete baseRaw.prompt;
    }

    if (state.models && state.models.length > 0) {
      baseRaw.models = [...state.models];
    } else {
      delete baseRaw.models;
    }

    if (state.nsfw !== null && state.nsfw !== undefined) baseRaw.nsfw = !!state.nsfw;
    else delete baseRaw.nsfw;
    if (state.censorNsfw !== null && state.censorNsfw !== undefined) baseRaw.censor_nsfw = !!state.censorNsfw;
    else delete baseRaw.censor_nsfw;
    if (state.trustedWorkers !== null && state.trustedWorkers !== undefined) baseRaw.trusted_workers = !!state.trustedWorkers;
    else delete baseRaw.trusted_workers;
    if (state.slowWorkers !== null && state.slowWorkers !== undefined) baseRaw.slow_workers = !!state.slowWorkers;
    else delete baseRaw.slow_workers;
    if (state.extraSlowWorkers !== null && state.extraSlowWorkers !== undefined) baseRaw.extra_slow_workers = !!state.extraSlowWorkers;
    else delete baseRaw.extra_slow_workers;
    if (state.allowDowngrade !== null && state.allowDowngrade !== undefined) baseRaw.allow_downgrade = !!state.allowDowngrade;
    else delete baseRaw.allow_downgrade;
    if (state.replacementFilter !== null && state.replacementFilter !== undefined) baseRaw.replacement_filter = !!state.replacementFilter;
    else delete baseRaw.replacement_filter;

    if (state.steps > 0) rawParams.steps = state.steps; else delete rawParams.steps;
    if (state.imageCount && state.imageCount > 0) rawParams.n = state.imageCount; else delete rawParams.n;
    if (state.sampler) rawParams.sampler_name = state.sampler; else delete rawParams.sampler_name;
    if (state.cfg > 0) rawParams.cfg_scale = state.cfg; else delete rawParams.cfg_scale;
    if (state.height > 0) rawParams.height = state.height; else delete rawParams.height;
    if (state.width > 0) rawParams.width = state.width; else delete rawParams.width;
    if (state.karras === true || state.karras === false) rawParams.karras = state.karras;
    else delete rawParams.karras;
    if (state.scheduler) rawParams.scheduler = state.scheduler; else delete rawParams.scheduler;
    if (state.hiresFix === true || state.hiresFix === false) rawParams.hires_fix = state.hiresFix;
    else delete rawParams.hires_fix;
    if (state.transparent === true || state.transparent === false) rawParams.transparent = state.transparent;
    else delete rawParams.transparent;
    if (state.tiling === true || state.tiling === false) rawParams.tiling = state.tiling;
    else delete rawParams.tiling;
    if (state.clipSkip > 0) rawParams.clip_skip = state.clipSkip; else delete rawParams.clip_skip;
    if (state.seed) rawParams.seed = String(state.seed); else delete rawParams.seed;
    if (state.postProcessing && state.postProcessing.length > 0) {
      rawParams.post_processing = [...state.postProcessing];
    } else {
      delete rawParams.post_processing;
    }
    if (state.faceFixerStrength !== null && state.faceFixerStrength !== undefined) {
      rawParams.facefixer_strength = state.faceFixerStrength;
    } else {
      delete rawParams.facefixer_strength;
    }
    if (state.loras && state.loras.length > 0) rawParams.loras = structuredClone(state.loras);
    else delete rawParams.loras;
    if (state.tis && state.tis.length > 0) rawParams.tis = structuredClone(state.tis);
    else delete rawParams.tis;

    if (Object.keys(rawParams).length > 0) {
      baseRaw.params = rawParams;
    } else {
      delete baseRaw.params;
    }
    if (state.styleName) baseRaw.style = state.styleName;
    else delete baseRaw.style;
    delete baseRaw.styleid;
    if (state.styleId) baseRaw.styleId = state.styleId;
    else delete baseRaw.styleId;
    if (state.overridesStyleLoras === true || state.overridesStyleLoras === false) {
      baseRaw.overridesStyleLoras = state.overridesStyleLoras;
    } else {
      delete baseRaw.overridesStyleLoras;
    }
    return baseRaw;
  }

  function extractStateFromRequestPayload(obj, extras = {}) {
    const pObj = obj.params && typeof obj.params === "object" && !Array.isArray(obj.params) ? obj.params : obj;
    const rawPrompt = typeof obj.prompt === "string" ? obj.prompt : "";
    const split = splitPrompt(rawPrompt);
    const negCandidate =
      (typeof obj.negative_prompt === "string" && obj.negative_prompt) ||
      (typeof obj.negative === "string" && obj.negative) ||
      (typeof obj.uc === "string" && obj.uc) ||
      (typeof pObj.negative_prompt === "string" && pObj.negative_prompt) ||
      (typeof pObj.negative === "string" && pObj.negative) ||
      "";
    const positivePrompt = split.prompt;
    const negativePrompt = split.negativePrompt || negCandidate.trim();

    let models = [];
    if (Array.isArray(obj.models)) {
      models = obj.models.map((m) => String(m || "").trim()).filter(Boolean);
    } else {
      const single = normalizeModelParam(obj.model ?? obj.model_name ?? obj.modelName);
      if (single) models = [single];
    }
    const steps = toIntOrNull(pObj.steps) || 0;
    const cfg = toFloatOrNull(pObj.cfg_scale ?? pObj.cfg) || 0;
    const sampler = String(pObj.sampler_name ?? pObj.sampler ?? "").trim();
    const scheduler = String(pObj.scheduler ?? "").trim();
    const karras = toBoolOrNull(pObj.karras);
    const width = toIntOrNull(pObj.width) || 0;
    const height = toIntOrNull(pObj.height) || 0;
    const clipSkip = toIntOrNull(pObj.clip_skip ?? pObj.clipskip ?? pObj.clip) || 0;
    const seed = pObj.seed !== undefined && pObj.seed !== null ? String(pObj.seed).trim() : "";
    const hiresFix = toBoolOrNull(pObj.hires_fix ?? obj.hires_fix);
    const transparent = toBoolOrNull(pObj.transparent ?? obj.transparent);
    const tiling = toBoolOrNull(pObj.tiling ?? obj.tiling);
    const postProcessing = parsePostProcessing(pObj.post_processing ?? obj.post_processing);
    const faceFixerStrength = toFloatOrNull(pObj.facefixer_strength ?? obj.facefixer_strength);
    const loras = Array.isArray(pObj.loras) ? pObj.loras : (Array.isArray(obj.loras) ? obj.loras : []);
    const tis = Array.isArray(pObj.tis) ? pObj.tis : (Array.isArray(obj.tis) ? obj.tis : []);
    const nsfw = toBoolOrNull(obj.nsfw);
    const censorNsfw = toBoolOrNull(obj.censor_nsfw);
    const trustedWorkers = toBoolOrNull(obj.trusted_workers);
    const slowWorkers = toBoolOrNull(obj.slow_workers);
    const extraSlowWorkers = toBoolOrNull(obj.extra_slow_workers);
    const allowDowngrade = toBoolOrNull(obj.allow_downgrade);
    const replacementFilter = toBoolOrNull(obj.replacement_filter);
    const imageCount = toIntOrNull(pObj.n ?? obj.n);

    const styleId = extras.styleId || (typeof (obj.styleId ?? obj.styleid) === "string" ? (obj.styleId ?? obj.styleid).trim() : null) || null;
    const styleName = extras.styleName || (typeof obj.style === "string" && obj.style.trim() && obj.style.trim().toLowerCase() !== "none" ? obj.style.trim() : null);
    const overridesStyleLoras = extras.overridesStyleLoras !== undefined
      ? toBoolOrNull(extras.overridesStyleLoras)
      : toBoolOrNull(obj.overridesStyleLoras);

    return {
      source: extras.source || "JSON Payload",
      prompt: positivePrompt,
      negativePrompt,
      models,
      seed,
      steps,
      cfg,
      clipSkip,
      sampler,
      scheduler,
      karras,
      width,
      height,
      hiresFix,
      transparent,
      tiling,
      postProcessing,
      faceFixerStrength,
      styleName,
      styleId,
      overridesStyleLoras,
      loras,
      tis,
      nsfw,
      censorNsfw,
      trustedWorkers,
      slowWorkers,
      extraSlowWorkers,
      allowDowngrade,
      replacementFilter,
      imageCount,
      rawRequestObject: structuredClone(obj),
    };
  }

  async function parseGenerationUrl(inputText) {
    const trimmed = String(inputText || "").trim();
    if (!trimmed) return { hasMetadata: false, error: null, state: null };

    let candidateUrl = trimmed;
    if (!/^https?:\/\//i.test(candidateUrl)) {
      const m = candidateUrl.match(/https?:\/\/\S+/i);
      if (!m) {
        return { hasMetadata: false, error: "Input is not an HTTP(S) URL.", state: null };
      }
      candidateUrl = m[0];
    }

    let parsedUri;
    try {
      parsedUri = new URL(candidateUrl);
    } catch {
      return { hasMetadata: false, error: "Malformed URL.", state: null };
    }
    if (parsedUri.protocol !== "http:" && parsedUri.protocol !== "https:") {
      return { hasMetadata: false, error: "Only HTTP/HTTPS URLs are supported.", state: null };
    }

    const params = {};
    collectQueryPairs(parsedUri.search ? parsedUri.search.slice(1) : "", params);
    if (parsedUri.hash && parsedUri.hash.length > 1) {
      parseFragmentParameters(parsedUri.hash.slice(1), params);
    }

    const decodedShare = params.share && params.share.trim() ? await decodeSharePayload(params.share) : null;
    if (decodedShare && decodedShare.kind === "query") {
      collectQueryPairs(decodedShare.queryString, params);
    }
    const shareJson = decodedShare && decodedShare.kind === "json" ? decodedShare.json : null;

    const studioPayload = await readStudioLink(params);
    if (studioPayload) {
      if (studioPayload.styleKey) {
        params.styleKey = studioPayload.styleKey;
        params.style = studioPayload.styleKey.split(":").slice(1).join(":");
      }
      if (studioPayload.title) params.title = studioPayload.title;
      if (studioPayload.overridesStyleLoras) params.overridesStyleLoras = "true";
    }

    let rootJson = null;
    if (studioPayload && studioPayload.kind === "full") {
      rootJson = studioPayload.request;
    } else if (shareJson) {
      rootJson = shareJson;
    } else {
      const jsonCandidate = params.request || params.params || params.create || params.data || params.json;
      rootJson = (jsonCandidate ? await decodeJsonObject(jsonCandidate) : null) || (studioPayload ? studioPayload.request : null);
    }

    let isArtBotJson = false;
    let jsonState = {};
    if (rootJson) {
      if (Array.isArray(rootJson.params) && rootJson.params[0] === "v1") {
        isArtBotJson = true;
        const arr = rootJson.params;
        const rawPrompt = typeof rootJson.prompt === "string" ? rootJson.prompt : "";
        const sp = splitPrompt(rawPrompt);
        const neg = sp.negativePrompt || String(rootJson.negative_prompt ?? rootJson.negative ?? rootJson.uc ?? "").trim();
        const arrayModel = typeof arr[7] === "string" && arr[7].trim() ? arr[7].trim() : null;
        const karrasFlag = toBoolOrNull(arr[8]);
        const postProc = parsePostProcessing(arr[9]);
        const stylePreset = typeof arr[11] === "string" && arr[11].trim() && arr[11].trim().toLowerCase() !== "none"
          ? arr[11].trim()
          : null;
        jsonState = {
          prompt: sp.prompt,
          negativePrompt: neg,
          models: arrayModel ? [arrayModel] : [],
          height: toIntOrNull(arr[1]) || 0,
          width: toIntOrNull(arr[2]) || 0,
          sampler: typeof arr[3] === "string" ? arr[3].trim() : "",
          steps: toIntOrNull(arr[4]) || 0,
          cfg: toFloatOrNull(arr[5]) || 0,
          seed: arr[6] !== undefined && arr[6] !== null ? String(arr[6]).trim() : "",
          scheduler: "",
          karras: karrasFlag,
          postProcessing: postProc,
          styleName: stylePreset,
          hiresFix: toBoolOrNull(arr[13]),
          clipSkip: toIntOrNull(arr[14]) || 0,
          rawRequestObject: null,
        };
      } else {
        jsonState = extractStateFromRequestPayload(rootJson);
      }
    }

    const rawPromptParam = params.prompt ?? params.p ?? params.prompt_text ?? jsonState.prompt ?? "";
    const split = splitPrompt(rawPromptParam);
    const prompt = split.prompt;
    const negativePrompt = String(
      params.negative_prompt ?? params.negative ?? params.np ?? params.neg_prompt ?? (split.negativePrompt || jsonState.negativePrompt || "")
    ).trim();

    const directModel = normalizeModelParam(params.model ?? params.model_name ?? params.modelname ?? params.models ?? params.m);
    const models = directModel ? [directModel] : (jsonState.models || []);
    const steps = toIntOrNull(params.steps ?? params.step) ?? jsonState.steps ?? 0;
    const cfg = toFloatOrNull(params.cfg_scale ?? params.cfg ?? params.scale) ?? jsonState.cfg ?? 0;
    const sampler = String(params.sampler ?? params.sampler_name ?? jsonState.sampler ?? "").trim();
    const scheduler = String(params.scheduler ?? params.schedule ?? jsonState.scheduler ?? "").trim();
    const karrasParam = toBoolOrNull(params.karras);
    const karras = karrasParam !== null ? karrasParam : (jsonState.karras ?? null);
    const seed = String(params.seed ?? jsonState.seed ?? "").trim();

    let width = toIntOrNull(params.width) ?? jsonState.width ?? 0;
    let height = toIntOrNull(params.height) ?? jsonState.height ?? 0;
    const sizeParam = params.size || params.resolution;
    if (sizeParam && sizeParam.toLowerCase().includes("x")) {
      const [sw, sh] = sizeParam.toLowerCase().split("x", 2);
      const pw = toIntOrNull(sw.trim());
      const ph = toIntOrNull(sh.trim());
      if (pw && ph) {
        width = pw;
        height = ph;
      }
    }

    const clipSkip = toIntOrNull(params.clip_skip ?? params.clipskip ?? params.clip) ?? jsonState.clipSkip ?? 0;
    const hiresFix = toBoolOrNull(params.hires_fix) ?? jsonState.hiresFix ?? null;
    const transparent = toBoolOrNull(params.transparent) ?? jsonState.transparent ?? null;
    const tiling = toBoolOrNull(params.tiling) ?? jsonState.tiling ?? null;
    const postProcessing = params.post_processing ? parsePostProcessing(params.post_processing) : (jsonState.postProcessing || []);
    const faceFixerStrength = toFloatOrNull(params.facefixer_strength) ?? jsonState.faceFixerStrength ?? null;
    const nsfw = toBoolOrNull(params.nsfw) ?? jsonState.nsfw ?? null;
    const censorNsfw = toBoolOrNull(params.censor_nsfw) ?? jsonState.censorNsfw ?? null;
    const trustedWorkers = jsonState.trustedWorkers ?? null;
    const slowWorkers = jsonState.slowWorkers ?? null;
    const extraSlowWorkers = jsonState.extraSlowWorkers ?? null;
    const allowDowngrade = jsonState.allowDowngrade ?? null;
    const replacementFilter = jsonState.replacementFilter ?? null;
    const imageCount = toIntOrNull(params.n ?? params.count) ?? jsonState.imageCount ?? null;

    let styleId = (params.styleId || params.styleid || "").trim() || null;
    if (!styleId && studioPayload && studioPayload.styleKey && studioPayload.styleKey.startsWith("native:")) {
      styleId = studioPayload.styleKey.slice("native:".length).trim() || null;
    }
    let styleName = (studioPayload && studioPayload.title) || (params.title || "").trim() || null;
    if (!styleName && studioPayload && studioPayload.styleKey && studioPayload.styleKey.startsWith("curated:")) {
      styleName = studioPayload.styleKey.slice("curated:".length).trim() || null;
    }
    if (!styleName && params.style && params.style.trim() && params.style.trim().toLowerCase() !== "none") {
      styleName = params.style.trim();
    }
    if (!styleName) styleName = jsonState.styleName || null;
    if (!styleId) styleId = jsonState.styleId || null;

    const loras = jsonState.loras || [];
    const tis = jsonState.tis || [];
    const overridesStyleLoras = studioPayload
      ? (studioPayload.overridesStyleLoras ?? jsonState.overridesStyleLoras ?? null)
      : (jsonState.overridesStyleLoras ?? null);

    const hasMetadata = Boolean(
      prompt ||
      negativePrompt ||
      models.length > 0 ||
      steps > 0 ||
      cfg > 0 ||
      sampler ||
      scheduler ||
      seed ||
      width > 0 ||
      height > 0 ||
      clipSkip > 0 ||
      karras !== null ||
      hiresFix !== null ||
      transparent !== null ||
      tiling !== null ||
      postProcessing.length > 0 ||
      faceFixerStrength !== null ||
      nsfw !== null ||
      censorNsfw !== null ||
      trustedWorkers !== null ||
      slowWorkers !== null ||
      extraSlowWorkers !== null ||
      allowDowngrade !== null ||
      replacementFilter !== null ||
      (imageCount !== null && imageCount > 0) ||
      loras.length > 0 ||
      tis.length > 0 ||
      studioPayload
    );

    const payloadSource = studioPayload && studioPayload.kind === "full"
      ? "AI Horde"
      : (decodedShare && decodedShare.kind === "query"
        ? "StableUI"
        : (shareJson && looksLikeArtBotPayload(shareJson) ? "ArtBot" : null));

    const host = (parsedUri.hostname || "").toLowerCase();
    const path = (parsedUri.pathname || "").toLowerCase();
    const hostHint = host.includes("artbot") ? "ArtBot"
      : (host.includes("aihorde") || host.includes("stablehorde") ? "AI Horde"
        : (host.includes("stableui") || host.includes("stable-ui") || ((host.includes("aqualxx") || host.includes("efreak")) && path.includes("stable-ui"))
          ? "StableUI"
          : (host === "horndogcop.github.io" ? "HordeSlop Studio" : null)));

    const state = {
      source: payloadSource || hostHint || "Web Link",
      prompt,
      negativePrompt,
      models,
      seed,
      steps,
      cfg,
      clipSkip,
      sampler,
      scheduler,
      karras,
      width,
      height,
      hiresFix,
      transparent,
      tiling,
      postProcessing,
      faceFixerStrength,
      styleName,
      styleId,
      overridesStyleLoras,
      loras,
      tis,
      nsfw,
      censorNsfw,
      trustedWorkers,
      slowWorkers,
      extraSlowWorkers,
      allowDowngrade,
      replacementFilter,
      imageCount,
      rawRequestObject: !isArtBotJson && rootJson ? structuredClone(rootJson) : null,
    };

    return {
      hasMetadata,
      error: hasMetadata ? null : "No generation parameters were found in this URL.",
      state,
      originalUrl: candidateUrl,
    };
  }

  // --- Encoders (mirroring GenerationShareEncoder.kt) ---
  function formatNumber(value) {
    const num = Number(value);
    if (!Number.isFinite(num)) return "0";
    if (Number.isInteger(num)) return String(num);
    return num.toFixed(4).replace(/0+$/, "").replace(/\.$/, "");
  }

  function hasMeaningfulData(state) {
    if (!state) return false;
    return Boolean(
      (state.prompt && state.prompt.trim()) ||
      (state.negativePrompt && state.negativePrompt.trim()) ||
      (state.models && state.models.length > 0) ||
      (state.seed && String(state.seed).trim()) ||
      state.steps > 0 ||
      state.cfg > 0 ||
      state.clipSkip > 0 ||
      (state.sampler && state.sampler.trim()) ||
      (state.scheduler && state.scheduler.trim()) ||
      state.width > 0 ||
      state.height > 0 ||
      state.styleName ||
      state.styleId ||
      (state.loras && state.loras.length > 0) ||
      (state.tis && state.tis.length > 0) ||
      (state.karras !== null && state.karras !== undefined) ||
      (state.hiresFix !== null && state.hiresFix !== undefined) ||
      (state.transparent !== null && state.transparent !== undefined) ||
      (state.tiling !== null && state.tiling !== undefined) ||
      (state.postProcessing && state.postProcessing.length > 0) ||
      (state.faceFixerStrength !== null && state.faceFixerStrength !== undefined) ||
      (state.nsfw !== null && state.nsfw !== undefined) ||
      (state.censorNsfw !== null && state.censorNsfw !== undefined) ||
      (state.trustedWorkers !== null && state.trustedWorkers !== undefined) ||
      (state.slowWorkers !== null && state.slowWorkers !== undefined) ||
      (state.extraSlowWorkers !== null && state.extraSlowWorkers !== undefined) ||
      (state.allowDowngrade !== null && state.allowDowngrade !== undefined) ||
      (state.replacementFilter !== null && state.replacementFilter !== undefined) ||
      (state.imageCount && state.imageCount > 0)
    );
  }

  function encodeArtBotV2(state) {
    if (!hasMeaningfulData(state)) {
      return { ok: false, format: "ARTBOT_V2", label: "ArtBot v2", message: "No generation parameters to encode." };
    }
    const warnings = [];
    if (state.models && state.models.length > 1) {
      warnings.push("ArtBot v2 share links only carry one model; extra models were omitted.");
    }
    if (state.loras && state.loras.length > 0) {
      warnings.push("ArtBot v2 share links do not include LoRA attachments.");
    }
    if (state.tis && state.tis.length > 0) {
      warnings.push("ArtBot v2 share links do not include Textual Inversion attachments.");
    }
    if (state.tiling === true || state.tiling === false) {
      warnings.push("ArtBot v2 share links do not preserve tiling.");
    }
    if (state.transparent === true || state.transparent === false) {
      warnings.push("ArtBot v2 share links do not preserve transparent generation.");
    }
    if (state.scheduler) {
      warnings.push(`ArtBot v2 share links do not store scheduler '${state.scheduler}'.`);
    }

    const hasDims = state.width > 0 && state.height > 0;
    const orientation = hasDims
      ? (state.height > state.width ? "portrait" : (state.width > state.height ? "landscape" : "square"))
      : null;

    const paramsArr = [
      "v1",
      state.height > 0 ? state.height : null,
      state.width > 0 ? state.width : null,
      state.sampler || null,
      state.steps > 0 ? state.steps : null,
      state.cfg > 0 ? state.cfg : null,
      state.seed ? String(state.seed) : null,
      (state.models && state.models[0]) || null,
      state.karras === true || state.karras === false ? state.karras : null,
      state.postProcessing && state.postProcessing.length > 0 ? [...state.postProcessing] : null,
      null,
      state.styleName || state.styleId || null,
      orientation,
      state.hiresFix === true || state.hiresFix === false ? state.hiresFix : null,
      state.clipSkip > 0 ? state.clipSkip : null,
    ];
    while (paramsArr.length > 1 && paramsArr[paramsArr.length - 1] === null) {
      paramsArr.pop();
    }

    const linkData = {};
    if (state.prompt) linkData.prompt = state.prompt;
    if (state.negativePrompt) linkData.negative = state.negativePrompt;
    linkData.params = paramsArr;

    const compressed = LZString.compressToEncodedURIComponent(JSON.stringify(linkData));
    if (!compressed) {
      return { ok: false, format: "ARTBOT_V2", label: "ArtBot v2", message: "Unable to compress ArtBot v2 share payload." };
    }
    return {
      ok: true,
      format: "ARTBOT_V2",
      label: "ArtBot v2",
      url: `${ARTBOT_BASE_URL}?share=${compressed}`,
      warnings,
    };
  }

  async function encodeStableUi(state) {
    if (!hasMeaningfulData(state)) {
      return { ok: false, format: "STABLE_UI", label: "StableUI", message: "No generation parameters to encode." };
    }
    const warnings = [];
    if (state.models && state.models.length > 1) {
      warnings.push("StableUI share links only include one model; extra models were omitted.");
    }
    if (state.loras && state.loras.length > 0) warnings.push("StableUI share links do not support LoRA attachments.");
    if (state.tis && state.tis.length > 0) warnings.push("StableUI share links do not support Textual Inversion attachments.");
    if (state.styleName || state.styleId) warnings.push("StableUI share links do not preserve style references.");
    if (state.transparent === true || state.transparent === false) warnings.push("StableUI share links do not preserve transparent generation.");
    if (state.scheduler) {
      warnings.push(`StableUI share links do not store scheduler '${state.scheduler}'.`);
    }

    const entries = [];
    const combinedPrompt = combinePrompt(state.prompt, state.negativePrompt);
    if (combinedPrompt) entries.push(["prompt", encodeUriComponentStrict(combinedPrompt)]);
    if (state.width > 0) entries.push(["width", String(state.width)]);
    if (state.height > 0) entries.push(["height", String(state.height)]);
    if (state.steps > 0) entries.push(["steps", String(state.steps)]);
    if (state.cfg > 0) entries.push(["cfg_scale", formatNumber(state.cfg)]);
    if (state.sampler) entries.push(["sampler_name", encodeUriComponentStrict(state.sampler)]);
    if (state.karras === true || state.karras === false) entries.push(["karras", String(state.karras)]);
    if (state.postProcessing && state.postProcessing.length > 0) {
      entries.push(["post_processing", JSON.stringify(state.postProcessing)]);
    }
    if (state.models && state.models[0]) {
      entries.push(["model_name", encodeUriComponentStrict(state.models[0])]);
    }
    if (state.seed) entries.push(["seed", encodeUriComponentStrict(String(state.seed))]);
    if (state.hiresFix === true || state.hiresFix === false) entries.push(["hires_fix", String(state.hiresFix)]);
    if (state.clipSkip > 0) entries.push(["clip_skip", String(state.clipSkip)]);
    if (state.tiling === true || state.tiling === false) entries.push(["tiling", String(state.tiling)]);

    if (entries.length === 0) {
      return { ok: false, format: "STABLE_UI", label: "StableUI", message: "No StableUI-compatible parameters to encode." };
    }

    const queryString = entries.map(([k, v]) => `${k}=${v}`).join("&");
    const deflated = await deflateRaw(textEncoder.encode(queryString));
    const encoded = encodeBase64(deflated, false, true);
    return {
      ok: true,
      format: "STABLE_UI",
      label: "StableUI",
      url: `${STABLE_UI_BASE_URL}?share=${encoded}`,
      warnings,
    };
  }

  async function encodeAiHorde(state) {
    if (!hasMeaningfulData(state)) {
      return { ok: false, format: "AI_HORDE", label: "aihorde.net", message: "No generation parameters to encode." };
    }
    const reqObj = buildNormalizedRequestPayload({
      ...state,
      styleName: null,
      styleId: null,
      overridesStyleLoras: null,
    }, { forShareLink: true });
    const bodyObject = {
      v: STUDIO_LINK_VERSION,
      request: reqObj,
    };
    if (state.overridesStyleLoras === true) {
      if (state.styleId) {
        bodyObject.styleId = state.styleId;
        bodyObject.overridesStyleLoras = true;
      } else if (state.styleName) {
        bodyObject.style = state.styleName;
        bodyObject.overridesStyleLoras = true;
      }
    }
    const deflated = await deflateRaw(textEncoder.encode(JSON.stringify(bodyObject)));
    const packed = encodeBase64(deflated, true, false);
    if (packed.length > STUDIO_LINK_MAX_PARAM_CHARS) {
      return {
        ok: false,
        format: "AI_HORDE",
        label: "aihorde.net",
        message: `Generation parameters exceed the maximum aihorde.net link length (${STUDIO_LINK_MAX_PARAM_CHARS} chars).`,
      };
    }
    const queryParts = [`r=${packed}`];
    if (state.styleId) queryParts.push(`styleId=${encodeUriComponentStrict(state.styleId)}`);
    else if (state.styleName) queryParts.push(`style=${encodeUriComponentStrict(state.styleName)}`);
    return {
      ok: true,
      format: "AI_HORDE",
      label: "aihorde.net",
      url: `${AI_HORDE_STUDIO_URL}?${queryParts.join("&")}`,
      warnings: [],
    };
  }

  async function encodeAllFormats(state) {
    const [aiHorde, stableUi, artBot] = await Promise.all([
      encodeAiHorde(state),
      encodeStableUi(state),
      Promise.resolve(encodeArtBotV2(state)),
    ]);

    const candidates = [aiHorde, stableUi, artBot]
      .filter((r) => r.ok)
      .map((r) => {
        const qIdx = r.url.indexOf("?");
        const query = qIdx >= 0 ? r.url.slice(qIdx + 1) : "";
        return {
          ...r,
          rebasedUrl: query ? `${HORNDOGCOP_INSPECTOR_BASE_URL}?${query}` : null,
        };
      })
      .filter((r) => !!r.rebasedUrl);

    let shortest = null;
    for (const c of candidates) {
      if (!shortest || c.rebasedUrl.length < shortest.rebasedUrl.length) {
        shortest = c;
      }
    }

    const horndogcop = shortest
      ? {
          ok: true,
          format: "HORNDOGCOP_GITHUB_IO",
          label: "horndogcop.github.io",
          url: shortest.rebasedUrl,
          chosenEncoding: shortest.label,
          warnings: shortest.warnings,
        }
      : {
          ok: false,
          format: "HORNDOGCOP_GITHUB_IO",
          label: "horndogcop.github.io",
          message: aiHorde.message || stableUi.message || artBot.message || "Unable to encode URL.",
        };

    return {
      horndogcop,
      aiHorde,
      stableUi,
      artBot,
      shortestExternalFormat: [aiHorde, stableUi, artBot]
        .filter((r) => r.ok)
        .sort((a, b) => a.url.length - b.url.length)[0]?.format || null,
    };
  }

  function formatMetadataSummary(state) {
    if (!state) return "";
    const lines = [];
    if (state.prompt) lines.push(`Prompt: ${state.prompt}`);
    if (state.negativePrompt) lines.push(`Negative Prompt: ${state.negativePrompt}`);
    if (state.models && state.models.length) lines.push(`Models: ${state.models.join(", ")}`);
    if (state.styleName || state.styleId) {
      lines.push(`Style: ${[state.styleName, state.styleId ? `(${state.styleId})` : ""].filter(Boolean).join(" ")}`);
    }
    if (state.width > 0 && state.height > 0) lines.push(`Size: ${state.width}x${state.height}`);
    else if (state.width > 0) lines.push(`Width: ${state.width}`);
    else if (state.height > 0) lines.push(`Height: ${state.height}`);
    if (state.steps > 0) lines.push(`Steps: ${state.steps}`);
    if (state.cfg > 0) lines.push(`CFG Scale: ${formatNumber(state.cfg)}`);
    if (state.sampler) lines.push(`Sampler: ${state.sampler}`);
    if (state.scheduler) lines.push(`Scheduler: ${state.scheduler}`);
    if (state.clipSkip > 0) lines.push(`Clip Skip: ${state.clipSkip}`);
    if (state.seed) lines.push(`Seed: ${state.seed}`);
    if (state.imageCount && state.imageCount > 0) lines.push(`Batch Count (n): ${state.imageCount}`);
    const flags = [];
    if (state.hiresFix !== null && state.hiresFix !== undefined) flags.push(`Hires-Fix=${state.hiresFix}`);
    if (state.transparent !== null && state.transparent !== undefined) flags.push(`Transparent=${state.transparent}`);
    if (state.tiling !== null && state.tiling !== undefined) flags.push(`Tiling=${state.tiling}`);
    if (state.karras !== null && state.karras !== undefined) flags.push(`Karras=${state.karras}`);
    if (state.nsfw !== null) flags.push(`NSFW=${state.nsfw}`);
    if (state.censorNsfw !== null) flags.push(`CensorNSFW=${state.censorNsfw}`);
    if (state.trustedWorkers !== null) flags.push(`TrustedWorkers=${state.trustedWorkers}`);
    if (state.slowWorkers !== null) flags.push(`SlowWorkers=${state.slowWorkers}`);
    if (state.extraSlowWorkers !== null) flags.push(`ExtraSlowWorkers=${state.extraSlowWorkers}`);
    if (state.allowDowngrade !== null) flags.push(`AllowDowngrade=${state.allowDowngrade}`);
    if (state.replacementFilter !== null) flags.push(`PromptFilter=${state.replacementFilter}`);
    if (flags.length) lines.push(`Flags: ${flags.join(", ")}`);
    if (state.postProcessing && state.postProcessing.length) {
      lines.push(`Post-Processing: ${state.postProcessing.join(", ")}`);
    }
    if (state.faceFixerStrength !== null && state.faceFixerStrength !== undefined) {
      lines.push(`Face Fixer Strength: ${formatNumber(state.faceFixerStrength)}`);
    }
    if (state.loras && state.loras.length) {
      lines.push(`LoRAs: ${JSON.stringify(state.loras)}`);
    }
    if (state.tis && state.tis.length) {
      lines.push(`Embeddings/TIs: ${JSON.stringify(state.tis)}`);
    }
    return lines.join("\n");
  }

  return {
    HORNDOGCOP_INSPECTOR_BASE_URL,
    LZString,
    parseGenerationUrl,
    buildNormalizedRequestPayload,
    extractStateFromRequestPayload,
    encodeArtBotV2,
    encodeStableUi,
    encodeAiHorde,
    encodeAllFormats,
    formatMetadataSummary,
  };
});
