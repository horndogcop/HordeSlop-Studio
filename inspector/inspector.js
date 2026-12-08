(function (root, factory) {
  const api = factory(root);
  if (typeof module === "object" && module.exports) {
    module.exports = api;
  } else {
    root.HordeInspectorApp = api;
  }
})(typeof globalThis !== "undefined" ? globalThis : this, function (root) {
  "use strict";

  const SAMPLE_SHARE_STATE = {
    source: "Sample",
    prompt: "misty pine forest at dawn, volumetric god rays, atmospheric realism",
    negativePrompt: "blurry, lowres, watermark, text",
    models: ["Juggernaut XL"],
    seed: "987654321",
    steps: 28,
    cfg: 6.5,
    clipSkip: 2,
    sampler: "k_dpmpp_2m",
    scheduler: "karras",
    karras: true,
    width: 832,
    height: 1216,
    hiresFix: false,
    transparent: false,
    tiling: false,
    postProcessing: ["GFPGAN"],
    faceFixerStrength: 0.7,
    styleName: "Cinematic Dawn",
    styleId: null,
    overridesStyleLoras: false,
    loras: [{ name: "148291", model: 0.8, clip: 0.8, is_version: true }],
    tis: [],
    nsfw: false,
    censorNsfw: true,
    trustedWorkers: true,
    slowWorkers: true,
    extraSlowWorkers: false,
    allowDowngrade: true,
    replacementFilter: true,
    imageCount: 1,
    rawRequestObject: null,
  };

  function escapeHtml(text) {
    return String(text)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function highlightJson(jsonText) {
    const str = String(jsonText || "");
    const tokenRe = /("(?:\\u[a-fA-F0-9]{4}|\\[^u]|[^\\"])*"(?:\s*:)?|\b(?:true|false|null)\b|-?\d+(?:\.\d*)?(?:[eE][+\-]?\d+)?|[{}\[\],:])/g;
    let out = "";
    let lastIndex = 0;
    let match;
    while ((match = tokenRe.exec(str)) !== null) {
      if (match.index > lastIndex) {
        out += escapeHtml(str.slice(lastIndex, match.index));
      }
      const token = match[0];
      if (token.charAt(0) === '"') {
        if (token.endsWith(":")) {
          const quoteEnd = token.lastIndexOf('"') + 1;
          const keyPart = token.slice(0, quoteEnd);
          const tailPart = token.slice(quoteEnd);
          out += `<span class="json-key">${escapeHtml(keyPart)}</span><span class="json-punct">${escapeHtml(tailPart)}</span>`;
        } else {
          out += `<span class="json-string">${escapeHtml(token)}</span>`;
        }
      } else if (token === "true" || token === "false") {
        out += `<span class="json-boolean">${escapeHtml(token)}</span>`;
      } else if (token === "null") {
        out += `<span class="json-null">${escapeHtml(token)}</span>`;
      } else if (/^[{}\[\],:]$/.test(token)) {
        out += `<span class="json-punct">${escapeHtml(token)}</span>`;
      } else {
        out += `<span class="json-number">${escapeHtml(token)}</span>`;
      }
      lastIndex = tokenRe.lastIndex;
    }
    if (lastIndex < str.length) {
      out += escapeHtml(str.slice(lastIndex));
    }
    return out;
  }

  function createEmptyState() {
    return {
      source: "Manual",
      prompt: "",
      negativePrompt: "",
      models: [],
      seed: "",
      steps: 0,
      cfg: 0,
      clipSkip: 0,
      sampler: "",
      scheduler: "",
      karras: false,
      width: 0,
      height: 0,
      hiresFix: false,
      transparent: false,
      tiling: false,
      postProcessing: [],
      faceFixerStrength: null,
      styleName: null,
      styleId: null,
      overridesStyleLoras: false,
      loras: [],
      tis: [],
      nsfw: null,
      censorNsfw: null,
      trustedWorkers: null,
      slowWorkers: null,
      extraSlowWorkers: null,
      allowDowngrade: null,
      replacementFilter: null,
      imageCount: null,
      rawRequestObject: null,
    };
  }

  function parseCsvList(text) {
    return String(text || "")
      .split(",")
      .map((s) => s.trim())
      .filter(Boolean);
  }

  function parseTriState(value) {
    if (value === "true") return true;
    if (value === "false") return false;
    return null;
  }

  function formatTriState(val) {
    if (val === true) return "true";
    if (val === false) return "false";
    return "";
  }

  function parsePositiveInt(value) {
    const t = String(value || "").trim();
    if (!t) return 0;
    const n = Number(t);
    return Number.isFinite(n) && n > 0 ? Math.trunc(n) : 0;
  }

  function parsePositiveFloat(value) {
    const t = String(value || "").trim();
    if (!t) return 0;
    const n = Number(t);
    return Number.isFinite(n) && n > 0 ? n : 0;
  }

  function parseOptionalFloat(value) {
    const t = String(value || "").trim();
    if (!t) return null;
    const n = Number(t);
    return Number.isFinite(n) ? n : null;
  }

  async function copyTextToClipboard(text) {
    if (navigator.clipboard && typeof navigator.clipboard.writeText === "function") {
      try {
        await navigator.clipboard.writeText(text);
        return true;
      } catch {
        // Fall through to execCommand fallback
      }
    }
    try {
      const ta = document.createElement("textarea");
      ta.value = text;
      ta.setAttribute("readonly", "");
      ta.style.position = "fixed";
      ta.style.left = "-9999px";
      document.body.appendChild(ta);
      ta.select();
      const ok = document.execCommand("copy");
      document.body.removeChild(ta);
      return ok;
    } catch {
      return false;
    }
  }

  function flashButtonCopied(btn, originalLabel) {
    if (!btn) return;
    const baseLabel = originalLabel || btn.dataset.baseLabel || btn.textContent;
    btn.dataset.baseLabel = baseLabel;
    btn.textContent = "Copied!";
    btn.classList.add("is-copied");
    if (btn._copyTimer) clearTimeout(btn._copyTimer);
    btn._copyTimer = setTimeout(() => {
      btn.textContent = btn.dataset.baseLabel || baseLabel;
      btn.classList.remove("is-copied");
    }, 1500);
  }

  function initInspectorDom() {
    if (typeof document === "undefined" || !root.HordeInspectorCodecs) return;
    const codecs = root.HordeInspectorCodecs;

    const els = {
      urlInput: document.getElementById("urlInput"),
      pasteBtn: document.getElementById("pasteBtn"),
      clearUrlBtn: document.getElementById("clearUrlBtn"),
      sampleBtn: document.getElementById("sampleBtn"),
      sourceBadge: document.getElementById("sourceBadge"),
      parseStatus: document.getElementById("parseStatus"),
      urlLengthInfo: document.getElementById("urlLengthInfo"),
      urlMessage: document.getElementById("urlMessage"),

      copyMetaBtn: document.getElementById("copyMetaBtn"),
      metaPrompt: document.getElementById("metaPrompt"),
      metaNegativePrompt: document.getElementById("metaNegativePrompt"),
      metaModels: document.getElementById("metaModels"),
      metaStyleName: document.getElementById("metaStyleName"),
      metaStyleId: document.getElementById("metaStyleId"),
      metaWidth: document.getElementById("metaWidth"),
      metaHeight: document.getElementById("metaHeight"),
      metaSteps: document.getElementById("metaSteps"),
      metaCfg: document.getElementById("metaCfg"),
      metaClipSkip: document.getElementById("metaClipSkip"),
      metaImageCount: document.getElementById("metaImageCount"),
      metaSampler: document.getElementById("metaSampler"),
      metaScheduler: document.getElementById("metaScheduler"),
      metaSeed: document.getElementById("metaSeed"),
      metaKarras: document.getElementById("metaKarras"),
      metaHiresFix: document.getElementById("metaHiresFix"),
      metaTiling: document.getElementById("metaTiling"),
      metaTransparent: document.getElementById("metaTransparent"),
      metaOverridesStyleLoras: document.getElementById("metaOverridesStyleLoras"),
      metaPostProcessing: document.getElementById("metaPostProcessing"),
      metaFaceFixerStrength: document.getElementById("metaFaceFixerStrength"),

      addLoraBtn: document.getElementById("addLoraBtn"),
      loraList: document.getElementById("loraList"),
      addTiBtn: document.getElementById("addTiBtn"),
      tiList: document.getElementById("tiList"),

      advancedFlagsDetails: document.getElementById("advancedFlagsDetails"),
      metaNsfw: document.getElementById("metaNsfw"),
      metaCensorNsfw: document.getElementById("metaCensorNsfw"),
      metaTrustedWorkers: document.getElementById("metaTrustedWorkers"),
      metaSlowWorkers: document.getElementById("metaSlowWorkers"),
      metaExtraSlowWorkers: document.getElementById("metaExtraSlowWorkers"),
      metaAllowDowngrade: document.getElementById("metaAllowDowngrade"),
      metaReplacementFilter: document.getElementById("metaReplacementFilter"),

      jsonModeColorBtn: document.getElementById("jsonModeColorBtn"),
      jsonModeEditBtn: document.getElementById("jsonModeEditBtn"),
      formatJsonBtn: document.getElementById("formatJsonBtn"),
      copyJsonBtn: document.getElementById("copyJsonBtn"),
      jsonValidationBadge: document.getElementById("jsonValidationBadge"),
      jsonValidationHint: document.getElementById("jsonValidationHint"),
      jsonColorView: document.getElementById("jsonColorView"),
      jsonEditor: document.getElementById("jsonEditor"),

      copyActiveLinkBtn: document.getElementById("copyActiveLinkBtn"),
      activeConverterBox: document.getElementById("activeConverterBox"),
      activeFormatTitle: document.getElementById("activeFormatTitle"),
      activeFormatMeta: document.getElementById("activeFormatMeta"),
      applyAddressBtn: document.getElementById("applyAddressBtn"),
      openActiveLinkBtn: document.getElementById("openActiveLinkBtn"),
      activeLinkOutput: document.getElementById("activeLinkOutput"),
      activeLinkWarnings: document.getElementById("activeLinkWarnings"),
      converterEmptyHint: document.getElementById("converterEmptyHint"),
      converterGrid: document.getElementById("converterGrid"),
    };

    let currentState = createEmptyState();
    let selectedFormat = "HORNDOGCOP_GITHUB_IO";
    let lastEncodedResults = null;
    let jsonEditMode = false;
    let urlDebounceTimer = null;
    let encodeSeq = 0;

    function setUrlMessage(kind, text) {
      if (!text) {
        els.urlMessage.textContent = "";
        els.urlMessage.className = "alert-banner hidden";
        return;
      }
      els.urlMessage.textContent = text;
      els.urlMessage.className = `alert-banner ${kind === "error" ? "alert-error" : "alert-warn"}`;
    }

    function updateStatusBar(sourceText, statusText, urlText) {
      if (sourceText) {
        els.sourceBadge.textContent = sourceText;
        els.sourceBadge.classList.remove("hidden");
      } else {
        els.sourceBadge.textContent = "";
        els.sourceBadge.classList.add("hidden");
      }
      els.parseStatus.textContent = statusText || "";
      els.urlLengthInfo.textContent = urlText ? `Input: ${urlText.length} chars` : "";
    }

    function setJsonMode(isEdit) {
      jsonEditMode = !!isEdit;
      els.jsonModeColorBtn.classList.toggle("active", !jsonEditMode);
      els.jsonModeColorBtn.setAttribute("aria-selected", String(!jsonEditMode));
      els.jsonModeEditBtn.classList.toggle("active", jsonEditMode);
      els.jsonModeEditBtn.setAttribute("aria-selected", String(jsonEditMode));
      els.jsonColorView.classList.toggle("hidden", jsonEditMode);
      els.jsonEditor.classList.toggle("hidden", !jsonEditMode);
      if (jsonEditMode) {
        els.jsonEditor.focus();
      }
    }

    function setJsonValidation(valid, message) {
      els.jsonValidationBadge.textContent = valid ? "Synced" : "Invalid JSON";
      els.jsonValidationBadge.className = `pill-badge ${valid ? "pill-teal" : "pill-error"}`;
      els.jsonValidationHint.textContent = message || (
        jsonEditMode
          ? "Edit JSON directly — valid changes update metadata & share links live."
          : "Switch to Edit JSON or double-click preview to edit raw JSON."
      );
    }

    function renderLoraRows() {
      els.loraList.textContent = "";
      const loras = Array.isArray(currentState.loras) ? currentState.loras : [];
      if (loras.length === 0) {
        const p = document.createElement("p");
        p.className = "empty-hint";
        p.textContent = "No LoRAs attached.";
        els.loraList.appendChild(p);
        return;
      }

      loras.forEach((lora, idx) => {
        const row = document.createElement("div");
        row.className = "attachment-row";

        const nameWrap = document.createElement("div");
        const nameLbl = document.createElement("label");
        nameLbl.className = "field-label";
        nameLbl.textContent = "Name / ID";
        const nameInput = document.createElement("input");
        nameInput.type = "text";
        nameInput.className = "field-control mono";
        nameInput.value = lora && lora.name != null ? String(lora.name) : "";
        nameInput.placeholder = "LoRA name or Civitai ID";
        nameInput.addEventListener("input", () => {
          currentState.loras[idx] = { ...(currentState.loras[idx] || {}), name: nameInput.value };
          onMetadataEdited();
        });
        nameWrap.append(nameLbl, nameInput);

        const modelWrap = document.createElement("div");
        const modelLbl = document.createElement("label");
        modelLbl.className = "field-label";
        modelLbl.textContent = "Model";
        const modelInput = document.createElement("input");
        modelInput.type = "number";
        modelInput.step = "0.05";
        modelInput.className = "field-control";
        modelInput.value = lora && lora.model != null ? String(lora.model) : (lora && lora.strength != null ? String(lora.strength) : "1");
        modelInput.addEventListener("input", () => {
          const val = parseOptionalFloat(modelInput.value);
          const next = { ...(currentState.loras[idx] || {}) };
          if (val !== null) next.model = val; else delete next.model;
          currentState.loras[idx] = next;
          onMetadataEdited();
        });
        modelWrap.append(modelLbl, modelInput);

        const clipWrap = document.createElement("div");
        const clipLbl = document.createElement("label");
        clipLbl.className = "field-label";
        clipLbl.textContent = "CLIP";
        const clipInput = document.createElement("input");
        clipInput.type = "number";
        clipInput.step = "0.05";
        clipInput.className = "field-control";
        clipInput.value = lora && lora.clip != null ? String(lora.clip) : "1";
        clipInput.addEventListener("input", () => {
          const val = parseOptionalFloat(clipInput.value);
          const next = { ...(currentState.loras[idx] || {}) };
          if (val !== null) next.clip = val; else delete next.clip;
          currentState.loras[idx] = next;
          onMetadataEdited();
        });
        clipWrap.append(clipLbl, clipInput);

        const verLbl = document.createElement("label");
        verLbl.className = "check-item";
        verLbl.title = "Treat name as Civitai model version ID";
        const verCheck = document.createElement("input");
        verCheck.type = "checkbox";
        verCheck.checked = Boolean(lora && lora.is_version);
        verCheck.addEventListener("change", () => {
          const next = { ...(currentState.loras[idx] || {}) };
          if (verCheck.checked) next.is_version = true; else delete next.is_version;
          currentState.loras[idx] = next;
          onMetadataEdited();
        });
        const verSpan = document.createElement("span");
        verSpan.textContent = "VerID";
        verLbl.append(verCheck, verSpan);

        const rmBtn = document.createElement("button");
        rmBtn.type = "button";
        rmBtn.className = "btn btn-sm";
        rmBtn.textContent = "Remove";
        rmBtn.addEventListener("click", () => {
          currentState.loras.splice(idx, 1);
          renderLoraRows();
          onMetadataEdited();
        });

        row.append(nameWrap, modelWrap, clipWrap, verLbl, rmBtn);
        els.loraList.appendChild(row);
      });
    }

    function renderTiRows() {
      els.tiList.textContent = "";
      const tis = Array.isArray(currentState.tis) ? currentState.tis : [];
      if (tis.length === 0) {
        const p = document.createElement("p");
        p.className = "empty-hint";
        p.textContent = "No Textual Inversions attached.";
        els.tiList.appendChild(p);
        return;
      }

      tis.forEach((ti, idx) => {
        const row = document.createElement("div");
        row.className = "attachment-row ti-row";

        const nameWrap = document.createElement("div");
        const nameLbl = document.createElement("label");
        nameLbl.className = "field-label";
        nameLbl.textContent = "Name / ID";
        const nameInput = document.createElement("input");
        nameInput.type = "text";
        nameInput.className = "field-control mono";
        nameInput.value = ti && ti.name != null ? String(ti.name) : "";
        nameInput.placeholder = "Embedding name or ID";
        nameInput.addEventListener("input", () => {
          currentState.tis[idx] = { ...(currentState.tis[idx] || {}), name: nameInput.value };
          onMetadataEdited();
        });
        nameWrap.append(nameLbl, nameInput);

        const strWrap = document.createElement("div");
        const strLbl = document.createElement("label");
        strLbl.className = "field-label";
        strLbl.textContent = "Strength";
        const strInput = document.createElement("input");
        strInput.type = "number";
        strInput.step = "0.05";
        strInput.className = "field-control";
        strInput.value = ti && ti.strength != null ? String(ti.strength) : "1";
        strInput.addEventListener("input", () => {
          const val = parseOptionalFloat(strInput.value);
          const next = { ...(currentState.tis[idx] || {}) };
          if (val !== null) next.strength = val; else delete next.strength;
          currentState.tis[idx] = next;
          onMetadataEdited();
        });
        strWrap.append(strLbl, strInput);

        const injWrap = document.createElement("div");
        const injLbl = document.createElement("label");
        injLbl.className = "field-label";
        injLbl.textContent = "Inject";
        const injSelect = document.createElement("select");
        injSelect.className = "field-control";
        [
          ["", "Default"],
          ["prompt", "prompt"],
          ["negprompt", "negprompt"],
        ].forEach(([val, lbl]) => {
          const opt = document.createElement("option");
          opt.value = val;
          opt.textContent = lbl;
          injSelect.appendChild(opt);
        });
        injSelect.value = ti && ti.inject_ti ? String(ti.inject_ti) : "";
        injSelect.addEventListener("change", () => {
          const next = { ...(currentState.tis[idx] || {}) };
          if (injSelect.value) next.inject_ti = injSelect.value; else delete next.inject_ti;
          currentState.tis[idx] = next;
          onMetadataEdited();
        });
        injWrap.append(injLbl, injSelect);

        const rmBtn = document.createElement("button");
        rmBtn.type = "button";
        rmBtn.className = "btn btn-sm";
        rmBtn.textContent = "Remove";
        rmBtn.addEventListener("click", () => {
          currentState.tis.splice(idx, 1);
          renderTiRows();
          onMetadataEdited();
        });

        row.append(nameWrap, strWrap, injWrap, rmBtn);
        els.tiList.appendChild(row);
      });
    }

    function syncMetadataFormFromState() {
      els.metaPrompt.value = currentState.prompt || "";
      els.metaNegativePrompt.value = currentState.negativePrompt || "";
      els.metaModels.value = Array.isArray(currentState.models) ? currentState.models.join(", ") : "";
      els.metaStyleName.value = currentState.styleName || "";
      els.metaStyleId.value = currentState.styleId || "";
      els.metaWidth.value = currentState.width > 0 ? String(currentState.width) : "";
      els.metaHeight.value = currentState.height > 0 ? String(currentState.height) : "";
      els.metaSteps.value = currentState.steps > 0 ? String(currentState.steps) : "";
      els.metaCfg.value = currentState.cfg > 0 ? String(currentState.cfg) : "";
      els.metaClipSkip.value = currentState.clipSkip > 0 ? String(currentState.clipSkip) : "";
      els.metaImageCount.value = currentState.imageCount && currentState.imageCount > 0 ? String(currentState.imageCount) : "";
      els.metaSampler.value = currentState.sampler || "";
      els.metaScheduler.value = currentState.scheduler || "";
      els.metaSeed.value = currentState.seed || "";
      els.metaKarras.checked = Boolean(currentState.karras);
      els.metaHiresFix.checked = Boolean(currentState.hiresFix);
      els.metaTiling.checked = Boolean(currentState.tiling);
      els.metaTransparent.checked = Boolean(currentState.transparent);
      els.metaOverridesStyleLoras.checked = Boolean(currentState.overridesStyleLoras);
      els.metaPostProcessing.value = Array.isArray(currentState.postProcessing) ? currentState.postProcessing.join(", ") : "";
      els.metaFaceFixerStrength.value =
        currentState.faceFixerStrength !== null && currentState.faceFixerStrength !== undefined
          ? String(currentState.faceFixerStrength)
          : "";

      els.metaNsfw.value = formatTriState(currentState.nsfw);
      els.metaCensorNsfw.value = formatTriState(currentState.censorNsfw);
      els.metaTrustedWorkers.value = formatTriState(currentState.trustedWorkers);
      els.metaSlowWorkers.value = formatTriState(currentState.slowWorkers);
      els.metaExtraSlowWorkers.value = formatTriState(currentState.extraSlowWorkers);
      els.metaAllowDowngrade.value = formatTriState(currentState.allowDowngrade);
      els.metaReplacementFilter.value = formatTriState(currentState.replacementFilter);

      const hasAnyAdvancedFlag = [
        currentState.nsfw,
        currentState.censorNsfw,
        currentState.trustedWorkers,
        currentState.slowWorkers,
        currentState.extraSlowWorkers,
        currentState.allowDowngrade,
        currentState.replacementFilter,
      ].some((v) => v !== null && v !== undefined);
      if (hasAnyAdvancedFlag) {
        els.advancedFlagsDetails.open = true;
      }

      renderLoraRows();
      renderTiRows();
    }

    function readMetadataFormIntoState() {
      const schedulerVal = els.metaScheduler.value.trim();
      const karrasChecked = els.metaKarras.checked;
      currentState.prompt = els.metaPrompt.value;
      currentState.negativePrompt = els.metaNegativePrompt.value;
      currentState.models = parseCsvList(els.metaModels.value);
      currentState.styleName = els.metaStyleName.value.trim() || null;
      currentState.styleId = els.metaStyleId.value.trim() || null;
      currentState.width = parsePositiveInt(els.metaWidth.value);
      currentState.height = parsePositiveInt(els.metaHeight.value);
      currentState.steps = parsePositiveInt(els.metaSteps.value);
      currentState.cfg = parsePositiveFloat(els.metaCfg.value);
      currentState.clipSkip = parsePositiveInt(els.metaClipSkip.value);
      const count = parsePositiveInt(els.metaImageCount.value);
      currentState.imageCount = count > 0 ? count : null;
      currentState.sampler = els.metaSampler.value.trim();
      currentState.scheduler = schedulerVal;
      currentState.karras = karrasChecked;
      currentState.seed = els.metaSeed.value.trim();
      currentState.hiresFix = els.metaHiresFix.checked;
      currentState.tiling = els.metaTiling.checked;
      currentState.transparent = els.metaTransparent.checked;
      currentState.overridesStyleLoras = els.metaOverridesStyleLoras.checked;
      currentState.postProcessing = parseCsvList(els.metaPostProcessing.value);
      currentState.faceFixerStrength = parseOptionalFloat(els.metaFaceFixerStrength.value);
      currentState.nsfw = parseTriState(els.metaNsfw.value);
      currentState.censorNsfw = parseTriState(els.metaCensorNsfw.value);
      currentState.trustedWorkers = parseTriState(els.metaTrustedWorkers.value);
      currentState.slowWorkers = parseTriState(els.metaSlowWorkers.value);
      currentState.extraSlowWorkers = parseTriState(els.metaExtraSlowWorkers.value);
      currentState.allowDowngrade = parseTriState(els.metaAllowDowngrade.value);
      currentState.replacementFilter = parseTriState(els.metaReplacementFilter.value);
    }

    function renderJsonDisplays(prettyText, updateTextarea = true) {
      els.jsonColorView.innerHTML = highlightJson(prettyText);
      if (updateTextarea) {
        els.jsonEditor.value = prettyText;
      }
      setJsonValidation(true);
    }

    function syncJsonFromState(updateTextarea = true) {
      const payload = codecs.buildNormalizedRequestPayload(currentState);
      const pretty = JSON.stringify(payload, null, 2);
      renderJsonDisplays(pretty, updateTextarea);
    }

    function getCurrentJsonCopyText() {
      if (jsonEditMode && els.jsonEditor.value.trim()) {
        return els.jsonEditor.value;
      }
      const payload = codecs.buildNormalizedRequestPayload(currentState);
      return JSON.stringify(payload, null, 2);
    }

    function renderWarningsList(ulEl, warnings) {
      ulEl.textContent = "";
      if (!warnings || warnings.length === 0) {
        ulEl.classList.add("hidden");
        return;
      }
      warnings.forEach((w) => {
        const li = document.createElement("li");
        li.textContent = w;
        ulEl.appendChild(li);
      });
      ulEl.classList.remove("hidden");
    }

    function renderConverterResults(encoded) {
      lastEncodedResults = encoded;
      const items = [encoded.horndogcop, encoded.aiHorde, encoded.stableUi, encoded.artBot];
      const anySuccess = items.some((x) => x.ok);

      if (!anySuccess) {
        els.activeConverterBox.classList.add("hidden");
        els.converterGrid.classList.add("hidden");
        els.converterEmptyHint.classList.remove("hidden");
        return;
      }

      els.converterEmptyHint.classList.add("hidden");
      els.converterGrid.classList.remove("hidden");

      let activeItem = items.find((item) => item.format === selectedFormat) || encoded.horndogcop;
      if (!activeItem.ok) {
        const fallbackOk = items.find((item) => item.ok);
        if (fallbackOk) {
          activeItem = fallbackOk;
          selectedFormat = fallbackOk.format;
        }
      }

      if (activeItem && activeItem.ok) {
        els.activeConverterBox.classList.remove("hidden");
        els.activeFormatTitle.textContent = activeItem.label;
        const metaParts = [`${activeItem.url.length} chars`];
        if (activeItem.chosenEncoding) {
          metaParts.unshift(`Auto-shortest via ${activeItem.chosenEncoding}`);
        } else if (activeItem.format === encoded.shortestExternalFormat) {
          metaParts.unshift("Most compact format");
        }
        els.activeFormatMeta.textContent = metaParts.join(" · ");
        els.activeLinkOutput.value = activeItem.url;
        els.openActiveLinkBtn.href = activeItem.url;
        els.openActiveLinkBtn.classList.remove("hidden");
        els.copyActiveLinkBtn.disabled = false;
        els.applyAddressBtn.disabled = false;
        renderWarningsList(els.activeLinkWarnings, activeItem.warnings);
      } else {
        els.activeConverterBox.classList.add("hidden");
        els.copyActiveLinkBtn.disabled = true;
      }

      els.converterGrid.textContent = "";
      items.forEach((item) => {
        const card = document.createElement("article");
        const isSelected = item.format === selectedFormat;
        card.className = `converter-card${isSelected ? " is-selected" : ""}`;

        const top = document.createElement("div");
        top.className = "converter-card-top";

        const title = document.createElement("span");
        title.className = "converter-title";
        title.textContent = item.label;

        const badges = document.createElement("div");
        badges.className = "converter-badges";

        if (item.ok) {
          const lenPill = document.createElement("span");
          lenPill.className = "pill-badge";
          lenPill.textContent = `${item.url.length} chars`;
          badges.appendChild(lenPill);

          if (item.format === "HORNDOGCOP_GITHUB_IO") {
            const pickedPill = document.createElement("span");
            pickedPill.className = "pill-badge pill-teal";
            pickedPill.textContent = `Most Compact (${item.chosenEncoding})`;
            badges.appendChild(pickedPill);
          } else if (item.format === encoded.shortestExternalFormat) {
            const bestExtPill = document.createElement("span");
            bestExtPill.className = "pill-badge pill-teal";
            bestExtPill.textContent = "Most Compact External";
            badges.appendChild(bestExtPill);
          }
        } else {
          const errPill = document.createElement("span");
          errPill.className = "pill-badge pill-amber";
          errPill.textContent = "Unavailable";
          badges.appendChild(errPill);
        }

        if (isSelected) {
          const selPill = document.createElement("span");
          selPill.className = "pill-badge pill-teal";
          selPill.textContent = "Selected";
          badges.appendChild(selPill);
        }

        top.append(title, badges);
        card.appendChild(top);

        if (item.ok) {
          const urlBox = document.createElement("input");
          urlBox.type = "text";
          urlBox.readOnly = true;
          urlBox.className = "converter-url-box";
          urlBox.value = item.url;
          urlBox.setAttribute("aria-label", `${item.label} URL`);
          urlBox.addEventListener("focus", () => urlBox.select());
          card.appendChild(urlBox);

          if (item.warnings && item.warnings.length > 0) {
            const warnList = document.createElement("ul");
            warnList.className = "converter-warnings";
            item.warnings.forEach((w) => {
              const li = document.createElement("li");
              li.textContent = w;
              warnList.appendChild(li);
            });
            card.appendChild(warnList);
          }

          const actions = document.createElement("div");
          actions.className = "converter-actions";

          const selectBtn = document.createElement("button");
          selectBtn.type = "button";
          selectBtn.className = `btn btn-sm${isSelected ? " btn-primary" : ""}`;
          selectBtn.textContent = isSelected ? "Selected" : "Select";
          selectBtn.addEventListener("click", () => {
            selectedFormat = item.format;
            renderConverterResults(lastEncodedResults);
          });

          const copyBtn = document.createElement("button");
          copyBtn.type = "button";
          copyBtn.className = "btn btn-sm";
          copyBtn.textContent = "Copy";
          copyBtn.addEventListener("click", async () => {
            const ok = await copyTextToClipboard(item.url);
            if (ok) flashButtonCopied(copyBtn, "Copy");
          });

          const openLink = document.createElement("a");
          openLink.className = "btn btn-sm";
          openLink.href = item.url;
          openLink.target = "_blank";
          openLink.rel = "noopener noreferrer";
          openLink.textContent = "Open";

          const inspectBtn = document.createElement("button");
          inspectBtn.type = "button";
          inspectBtn.className = "btn btn-sm";
          inspectBtn.textContent = "Load";
          inspectBtn.title = "Load this converted URL back into the inspector";
          inspectBtn.addEventListener("click", () => {
            els.urlInput.value = item.url;
            processUrl(item.url);
          });

          actions.append(selectBtn, copyBtn, openLink, inspectBtn);
          card.appendChild(actions);
        } else {
          const msg = document.createElement("p");
          msg.className = "empty-hint";
          msg.textContent = item.message || "Unable to convert into this format.";
          card.appendChild(msg);
        }

        els.converterGrid.appendChild(card);
      });
    }

    async function refreshConverter() {
      const seq = ++encodeSeq;
      const encoded = await codecs.encodeAllFormats(currentState);
      if (seq !== encodeSeq) return;
      renderConverterResults(encoded);
    }

    function onMetadataEdited() {
      readMetadataFormIntoState();
      syncJsonFromState(true);
      updateStatusBar("Edited", "Parameters updated from metadata fields.", els.urlInput.value.trim());
      refreshConverter();
    }

    async function processUrl(rawUrl) {
      const trimmed = String(rawUrl || "").trim();
      if (!trimmed) {
        setUrlMessage(null, "");
        updateStatusBar("", "Paste a link or edit parameters below to build share links.", "");
        return;
      }

      const result = await codecs.parseGenerationUrl(trimmed);
      if (result.hasMetadata && result.state) {
        currentState = result.state;
        setUrlMessage(null, "");
        updateStatusBar(result.state.source, "Decoded generation metadata successfully.", trimmed);
        syncMetadataFormFromState();
        syncJsonFromState(true);
        await refreshConverter();
      } else {
        updateStatusBar("Unparsed", "Waiting for valid generation parameters.", trimmed);
        setUrlMessage("warn", result.error || "No generation parameters were found in this URL.");
      }
    }

    // Wire URL Input & Auto-Submit
    els.urlInput.addEventListener("input", () => {
      if (urlDebounceTimer) clearTimeout(urlDebounceTimer);
      const val = els.urlInput.value;
      urlDebounceTimer = setTimeout(() => {
        processUrl(val);
      }, 120);
    });

    els.urlInput.addEventListener("paste", () => {
      setTimeout(() => {
        if (urlDebounceTimer) clearTimeout(urlDebounceTimer);
        processUrl(els.urlInput.value);
      }, 0);
    });

    els.urlInput.addEventListener("change", () => {
      if (urlDebounceTimer) clearTimeout(urlDebounceTimer);
      processUrl(els.urlInput.value);
    });

    els.pasteBtn.addEventListener("click", async () => {
      if (!navigator.clipboard || typeof navigator.clipboard.readText !== "function") {
        els.urlInput.focus();
        setUrlMessage("warn", "Direct clipboard read is unavailable in this browser. Focus the URL box and press Ctrl+V / Cmd+V to paste and auto-parse.");
        return;
      }
      try {
        const text = await navigator.clipboard.readText();
        const trimmed = (text || "").trim();
        if (!trimmed) {
          setUrlMessage("warn", "Clipboard is empty.");
          return;
        }
        els.urlInput.value = trimmed;
        await processUrl(trimmed);
      } catch {
        els.urlInput.focus();
        setUrlMessage("warn", "Clipboard access was denied by the browser. Press Ctrl+V / Cmd+V in the URL field to paste and auto-parse.");
      }
    });

    els.clearUrlBtn.addEventListener("click", () => {
      els.urlInput.value = "";
      currentState = createEmptyState();
      syncMetadataFormFromState();
      syncJsonFromState(true);
      refreshConverter();
      setUrlMessage(null, "");
      updateStatusBar("", "Cleared. Paste a URL or edit parameters below.", "");
      if (window.location.search || window.location.hash) {
        try {
          window.history.replaceState(null, "", window.location.pathname);
        } catch {
          // ignore
        }
      }
    });

    els.sampleBtn.addEventListener("click", async () => {
      const encoded = await codecs.encodeAllFormats(SAMPLE_SHARE_STATE);
      const sampleUrl = encoded.horndogcop.ok ? encoded.horndogcop.url : "";
      if (sampleUrl) {
        els.urlInput.value = sampleUrl;
        await processUrl(sampleUrl);
      } else {
        currentState = structuredClone(SAMPLE_SHARE_STATE);
        syncMetadataFormFromState();
        syncJsonFromState(true);
        await refreshConverter();
      }
    });

    // Wire Metadata Inputs
    const metaTextAndNumberInputs = [
      els.metaPrompt,
      els.metaNegativePrompt,
      els.metaModels,
      els.metaStyleName,
      els.metaStyleId,
      els.metaWidth,
      els.metaHeight,
      els.metaSteps,
      els.metaCfg,
      els.metaClipSkip,
      els.metaImageCount,
      els.metaSampler,
      els.metaScheduler,
      els.metaSeed,
      els.metaPostProcessing,
      els.metaFaceFixerStrength,
    ];
    metaTextAndNumberInputs.forEach((el) => {
      el.addEventListener("input", onMetadataEdited);
    });

    els.metaKarras.addEventListener("change", () => {
      const sched = els.metaScheduler.value.trim();
      if (!els.metaKarras.checked && sched.toLowerCase() === "karras") {
        els.metaScheduler.value = "";
      }
      onMetadataEdited();
    });

    [
      els.metaHiresFix,
      els.metaTiling,
      els.metaTransparent,
      els.metaOverridesStyleLoras,
      els.metaNsfw,
      els.metaCensorNsfw,
      els.metaTrustedWorkers,
      els.metaSlowWorkers,
      els.metaExtraSlowWorkers,
      els.metaAllowDowngrade,
      els.metaReplacementFilter,
    ].forEach((el) => {
      el.addEventListener("change", onMetadataEdited);
    });

    els.addLoraBtn.addEventListener("click", () => {
      if (!Array.isArray(currentState.loras)) currentState.loras = [];
      currentState.loras.push({ name: "", model: 1, clip: 1 });
      renderLoraRows();
      onMetadataEdited();
    });

    els.addTiBtn.addEventListener("click", () => {
      if (!Array.isArray(currentState.tis)) currentState.tis = [];
      currentState.tis.push({ name: "", strength: 1 });
      renderTiRows();
      onMetadataEdited();
    });

    els.copyMetaBtn.addEventListener("click", async () => {
      readMetadataFormIntoState();
      const summary = codecs.formatMetadataSummary(currentState);
      if (!summary) {
        setUrlMessage("warn", "No metadata fields are populated to copy.");
        return;
      }
      const ok = await copyTextToClipboard(summary);
      if (ok) flashButtonCopied(els.copyMetaBtn, "Copy Metadata");
    });

    // Wire JSON Editor & Colorized Toggle
    els.jsonModeColorBtn.addEventListener("click", () => setJsonMode(false));
    els.jsonModeEditBtn.addEventListener("click", () => setJsonMode(true));
    els.jsonColorView.addEventListener("dblclick", () => setJsonMode(true));

    els.formatJsonBtn.addEventListener("click", () => {
      const text = els.jsonEditor.value.trim();
      if (!text) {
        syncJsonFromState(true);
        return;
      }
      try {
        const parsed = JSON.parse(text);
        if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
          setJsonValidation(false, "Top-level JSON must be an object {...}.");
          return;
        }
        const pretty = JSON.stringify(parsed, null, 2);
        currentState = codecs.extractStateFromRequestPayload(parsed, { source: currentState.source || "JSON Payload" });
        syncMetadataFormFromState();
        renderJsonDisplays(pretty, true);
        refreshConverter();
      } catch (err) {
        setJsonValidation(false, `Cannot format invalid JSON: ${err.message}`);
      }
    });

    els.jsonEditor.addEventListener("input", () => {
      const raw = els.jsonEditor.value;
      if (!raw.trim()) {
        setJsonValidation(false, "JSON payload is empty.");
        return;
      }
      try {
        const parsed = JSON.parse(raw);
        if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
          setJsonValidation(false, "Top-level JSON value must be an object {...}.");
          return;
        }
        currentState = codecs.extractStateFromRequestPayload(parsed, { source: "Edited JSON" });
        syncMetadataFormFromState();
        els.jsonColorView.innerHTML = highlightJson(JSON.stringify(parsed, null, 2));
        setJsonValidation(true, "Valid JSON — synced with Metadata & Share Links.");
        updateStatusBar("Edited JSON", "Parameters updated from JSON editor.", els.urlInput.value.trim());
        refreshConverter();
      } catch (err) {
        setJsonValidation(false, `Syntax error: ${err.message}`);
      }
    });

    els.copyJsonBtn.addEventListener("click", async () => {
      const ok = await copyTextToClipboard(getCurrentJsonCopyText());
      if (ok) flashButtonCopied(els.copyJsonBtn, "Copy JSON");
    });

    // Wire Converter Active Actions
    els.copyActiveLinkBtn.addEventListener("click", async () => {
      const url = els.activeLinkOutput.value;
      if (!url) return;
      const ok = await copyTextToClipboard(url);
      if (ok) flashButtonCopied(els.copyActiveLinkBtn, "Copy Selected Link");
    });

    els.applyAddressBtn.addEventListener("click", () => {
      if (!lastEncodedResults || !lastEncodedResults.horndogcop || !lastEncodedResults.horndogcop.ok) return;
      const urlObj = new URL(lastEncodedResults.horndogcop.url);
      const nextRelative = window.location.pathname + urlObj.search + urlObj.hash;
      try {
        window.history.replaceState(null, "", nextRelative);
        els.urlInput.value = window.location.href;
        updateStatusBar(currentState.source, "Browser URL updated to shortest horndogcop.github.io link.", window.location.href);
        flashButtonCopied(els.applyAddressBtn, "Sync Page URL");
        els.applyAddressBtn.textContent = "Updated!";
      } catch {
        // ignore history error
      }
    });

    function loadFromCurrentWindowLocation() {
      const hasSearch = Boolean(window.location.search && window.location.search.length > 1);
      const hasHash = Boolean(window.location.hash && window.location.hash.length > 1);
      if (hasSearch || hasHash) {
        els.urlInput.value = window.location.href;
        processUrl(window.location.href);
      } else {
        syncMetadataFormFromState();
        syncJsonFromState(true);
        refreshConverter();
      }
    }

    window.addEventListener("hashchange", loadFromCurrentWindowLocation);
    window.addEventListener("popstate", loadFromCurrentWindowLocation);

    loadFromCurrentWindowLocation();
  }

  if (typeof document !== "undefined") {
    if (document.readyState === "loading") {
      document.addEventListener("DOMContentLoaded", initInspectorDom);
    } else {
      initInspectorDom();
    }
  }

  return {
    escapeHtml,
    highlightJson,
    createEmptyState,
  };
});
