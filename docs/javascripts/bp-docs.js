// Interactive native <dialog> image lightbox, showcase carousel controls, and 1:1 bilingual language switcher for BuildPali's MkDocs Material docs.
(function () {
  const SHARED_GUIDES = new Set([
    "GETTING_STARTED",
    "EDITOR_GUI_GUIDE",
    "SELECTION_GUIDE",
    "EDIT_GUIDE",
    "NEAR_GUIDE",
    "GENERATE_GUIDE",
    "BRUSH_GUIDE",
    "CLIPBOARD_GUIDE",
    "SCHEMATIC_AND_HISTORY_GUIDE",
    "OBJECT_AND_ENTITY_GUIDE",
    "AUTOMATION_AND_WORLD_GUIDE",
    "SERVER_ADMIN_GUIDE",
  ]);

  const SHARED_REFS = new Set([
    "PATTERNS_REFERENCE",
    "MASKS_REFERENCE",
    "EXPRESSIONS_REFERENCE",
    "SERVER_CONFIG_REFERENCE",
    "FAQ",
    "DEVELOPER_API_GUIDE",
    "CONTRIBUTING_GUIDE",
  ]);

  const KO_TO_EN_SPECIAL = {
    "guides/user-guides/FROM_WORLDEDIT": "guides/MIGRATION_GUIDE",
    "guides/user-guides/FROM_AXIOM": "guides/MIGRATION_GUIDE",
    "guides/ai/AI_AGENT_GUIDE": "guides/AI_AND_MCP_GUIDE",
    "guides/ai/LOCAL_LLM_GUIDE": "guides/AI_AND_MCP_GUIDE",
    "spec/COMMANDS": "reference/COMMANDS",
  };

  const EN_TO_KO_SPECIAL = {
    "guides/MIGRATION_GUIDE": "guides/user-guides/FROM_WORLDEDIT",
    "guides/AI_AND_MCP_GUIDE": "guides/ai/AI_AGENT_GUIDE",
    "reference/COMMANDS": "spec/COMMANDS",
  };

  function stripIndexAndSlashes(path) {
    return path.replace(/\/index\.html$/i, "").replace(/^\/+|\/+$/g, "");
  }

  function mapKoToEn(rel) {
    if (!rel) return "";
    if (KO_TO_EN_SPECIAL[rel]) return KO_TO_EN_SPECIAL[rel];
    const g = rel.match(/^guides\/user-guides\/([^/]+)$/);
    if (g && SHARED_GUIDES.has(g[1])) return "guides/" + g[1];
    const r = rel.match(/^guides\/reference\/([^/]+)$/);
    if (r && SHARED_REFS.has(r[1])) return "reference/" + r[1];
    return "";
  }

  function mapEnToKo(rel) {
    if (!rel) return "";
    if (EN_TO_KO_SPECIAL[rel]) return EN_TO_KO_SPECIAL[rel];
    const g = rel.match(/^guides\/([^/]+)$/);
    if (g && SHARED_GUIDES.has(g[1])) return "guides/user-guides/" + g[1];
    const r = rel.match(/^reference\/([^/]+)$/);
    if (r && SHARED_REFS.has(r[1])) return "guides/reference/" + r[1];
    return "";
  }

  function normalizeBasePath(rawHref, fallback) {
    try {
      const path = new URL(rawHref || fallback, window.location.origin).pathname;
      return path.replace(/\/+$/, "") + "/";
    } catch (_) {
      return fallback;
    }
  }

  function initLanguageSwitcher() {
    const koLink = document.querySelector('.md-select__link[hreflang="ko"]');
    const enLink = document.querySelector('.md-select__link[hreflang="en"]');
    if (!koLink || !enLink) return;

    if (!koLink.dataset.bpBasePath) {
      koLink.dataset.bpBasePath = normalizeBasePath(koLink.getAttribute("href"), "/BuildPali/");
    }
    if (!enLink.dataset.bpBasePath) {
      enLink.dataset.bpBasePath = normalizeBasePath(enLink.getAttribute("href"), "/BuildPali/en/");
    }

    const koBase = koLink.dataset.bpBasePath;
    const enBase = enLink.dataset.bpBasePath;
    const pathname = window.location.pathname;
    const isEn = pathname === enBase.slice(0, -1) || pathname.startsWith(enBase);

    if (isEn) {
      const relEn = stripIndexAndSlashes(pathname.slice(enBase.length));
      const relKo = mapEnToKo(relEn);
      koLink.setAttribute("href", koBase + (relKo ? relKo + "/" : ""));
      enLink.setAttribute("href", enBase + (relEn ? relEn + "/" : ""));
    } else {
      const relKo = pathname.startsWith(koBase)
        ? stripIndexAndSlashes(pathname.slice(koBase.length))
        : "";
      const relEn = mapKoToEn(relKo);
      koLink.setAttribute("href", koBase + (relKo ? relKo + "/" : ""));
      enLink.setAttribute("href", enBase + (relEn ? relEn + "/" : ""));
    }
  }

  let supportsDisplayTransition;
  function canTransitionDisplay() {
    if (supportsDisplayTransition !== undefined) return supportsDisplayTransition;
    if (!window.CSS?.supports?.("transition-behavior", "allow-discrete") || !document.body) {
      return false;
    }
    const probe = document.createElement("div");
    probe.style.cssText = "transition: display 1s allow-discrete !important; display: block;";
    document.body.appendChild(probe);
    getComputedStyle(probe).display;
    probe.style.display = "none";
    supportsDisplayTransition = getComputedStyle(probe).display === "block";
    probe.remove();
    return supportsDisplayTransition;
  }

  function supportsTopLayerExit() {
    return Boolean(window.CSS?.supports?.("overlay", "auto") && canTransitionDisplay());
  }

  async function closeTopLayer(dialog) {
    if (!dialog.open) return;
    if (!supportsTopLayerExit()) {
      dialog.setAttribute("data-closing", "");
      const animations = dialog.getAnimations({ subtree: true });
      if (animations.length > 0) {
        await Promise.race([
          Promise.allSettled(animations.map((a) => a.finished)),
          new Promise((r) => setTimeout(r, 400)),
        ]);
      }
      if (!dialog.hasAttribute("data-closing")) return;
      dialog.removeAttribute("data-closing");
    }
    dialog.close();
  }

  function initLightbox() {
    let dialog = document.getElementById("bp-lightbox");
    if (!dialog) {
      dialog = document.createElement("dialog");
      dialog.id = "bp-lightbox";
      dialog.className = "bp-lightbox";
      dialog.setAttribute("closedby", "any");
      dialog.setAttribute("aria-labelledby", "bp-lightbox-caption");
      dialog.innerHTML =
        '<div class="bp-lightbox-bar">' +
        '<p id="bp-lightbox-caption" class="bp-lightbox-caption"></p>' +
        '<button type="button" class="bp-lightbox-close" aria-label="Close image preview" autofocus>&times;</button>' +
        "</div>" +
        '<div class="bp-lightbox-stage"><img alt="" /></div>';
      document.body.appendChild(dialog);

      dialog.querySelector(".bp-lightbox-close").addEventListener("click", () => closeTopLayer(dialog));

      dialog.addEventListener("cancel", (event) => {
        if (!supportsTopLayerExit()) {
          event.preventDefault();
          closeTopLayer(dialog);
        }
      });

      dialog.addEventListener("close", () => {
        dialog.removeAttribute("data-closing");
        dialog.returnValue = "";
      });

      // Fallback for browsers without native <dialog closedby="any">
      if (!("closedBy" in HTMLDialogElement.prototype)) {
        const outside = (e) => {
          const r = dialog.getBoundingClientRect();
          return e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom;
        };
        let pressedOutside = false;
        dialog.addEventListener("pointerdown", (e) => {
          pressedOutside = outside(e);
        });
        dialog.addEventListener("pointerup", (e) => {
          if (pressedOutside && outside(e)) closeTopLayer(dialog);
        });
      }
    }

    const modalImg = dialog.querySelector("img");
    const modalCap = dialog.querySelector("#bp-lightbox-caption");

    const openImage = (img) => {
      modalImg.src = img.currentSrc || img.src;
      modalImg.alt = img.alt || "";
      const isTall = img.naturalHeight > img.naturalWidth * 1.8;
      dialog.classList.toggle("is-tall", isTall);
      const fig = img.closest("figure");
      const cap = fig ? fig.querySelector("figcaption") : null;
      modalCap.textContent = cap ? cap.textContent.trim() : img.alt || "Image preview";
      dialog.removeAttribute("data-closing");
      if (!dialog.open) dialog.showModal();
      dialog.scrollTop = 0;
    };

    document
      .querySelectorAll(
        ".bp-shot img, .bp-scroll-frame img, .bp-carousel img, .bp-gallery img, .bp-symmetry img, .bp-panel-scroll img, .bp-panel-shelf img"
      )
      .forEach((img) => {
        if (img.dataset.bpZoomBound) return;
        img.dataset.bpZoomBound = "1";
        img.classList.add("bp-zoomable");
        img.setAttribute("tabindex", "0");
        img.setAttribute("role", "button");
        img.setAttribute("aria-haspopup", "dialog");
        img.addEventListener("click", () => openImage(img));
        img.addEventListener("keydown", (e) => {
          if (e.key === "Enter" || e.key === " ") {
            e.preventDefault();
            openImage(img);
          }
        });
      });
  }

  function initCarousels() {
    document.querySelectorAll(".bp-carousel-wrap").forEach((wrap) => {
      if (wrap.dataset.bpCarouselBound) return;
      wrap.dataset.bpCarouselBound = "1";
      const track = wrap.querySelector(".bp-carousel");
      const prev = wrap.querySelector(".bp-carousel-prev");
      const next = wrap.querySelector(".bp-carousel-next");
      if (!track || !prev || !next) return;

      const step = () => Math.max(320, Math.round(track.clientWidth * 0.78));
      prev.addEventListener("click", () => track.scrollBy({ left: -step(), behavior: "smooth" }));
      next.addEventListener("click", () => track.scrollBy({ left: step(), behavior: "smooth" }));
    });
  }

  function boot() {
    initLanguageSwitcher();
    initLightbox();
    initCarousels();
  }

  if (typeof document$ !== "undefined" && document$.subscribe) {
    document$.subscribe(boot);
  } else if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", boot);
  } else {
    boot();
  }
})();
