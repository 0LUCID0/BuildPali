// Interactive native <dialog> image lightbox, showcase carousel controls, and 1:1 bilingual language switcher for BuildPali's MkDocs Material docs.
(function () {
  // Every page of the Korean site and its English page. staticAudit check 34: both menus list exactly these.
  const PAGES = [
    ["guides/user-guides/GETTING_STARTED", "guides/GETTING_STARTED"],
    ["guides/user-guides/EDITOR_GUI_GUIDE", "guides/EDITOR_GUI_GUIDE"],
    ["guides/user-guides/FROM_WORLDEDIT", "guides/FROM_WORLDEDIT"],
    ["guides/user-guides/FROM_AXIOM", "guides/FROM_AXIOM"],
    ["guides/user-guides/SELECTION_GUIDE", "guides/SELECTION_GUIDE"],
    ["guides/user-guides/EDIT_GUIDE", "guides/EDIT_GUIDE"],
    ["guides/user-guides/NEAR_GUIDE", "guides/NEAR_GUIDE"],
    ["guides/user-guides/GENERATE_GUIDE", "guides/GENERATE_GUIDE"],
    ["guides/user-guides/BRUSH_GUIDE", "guides/BRUSH_GUIDE"],
    ["guides/user-guides/CLIPBOARD_GUIDE", "guides/CLIPBOARD_GUIDE"],
    ["guides/user-guides/SCHEMATIC_AND_HISTORY_GUIDE", "guides/SCHEMATIC_AND_HISTORY_GUIDE"],
    ["guides/user-guides/OBJECT_AND_ENTITY_GUIDE", "guides/OBJECT_AND_ENTITY_GUIDE"],
    ["guides/user-guides/AUTOMATION_AND_WORLD_GUIDE", "guides/AUTOMATION_AND_WORLD_GUIDE"],
    ["guides/user-guides/SERVER_ADMIN_GUIDE", "guides/SERVER_ADMIN_GUIDE"],
    ["guides/user-guides/COMMAND_GUIDE", "guides/COMMAND_GUIDE"],
    ["guides/ai/AI_AGENT_GUIDE", "guides/AI_AGENT_GUIDE"],
    ["guides/ai/LOCAL_LLM_GUIDE", "guides/LOCAL_LLM_GUIDE"],
    ["guides/MOD_COMPATIBILITY", "guides/MOD_COMPATIBILITY"],
    ["guides/reference/PATTERNS_REFERENCE", "reference/PATTERNS_REFERENCE"],
    ["guides/reference/MASKS_REFERENCE", "reference/MASKS_REFERENCE"],
    ["guides/reference/EXPRESSIONS_REFERENCE", "reference/EXPRESSIONS_REFERENCE"],
    ["guides/reference/SERVER_CONFIG_REFERENCE", "reference/SERVER_CONFIG_REFERENCE"],
    ["guides/reference/FAQ", "reference/FAQ"],
    ["guides/reference/DEVELOPER_API_GUIDE", "reference/DEVELOPER_API_GUIDE"],
    ["guides/reference/CONTRIBUTING_GUIDE", "reference/CONTRIBUTING_GUIDE"],
    ["spec/COMMANDS", "reference/COMMANDS"],
    ["FEATURE_COMPARISON", "FEATURE_COMPARISON"],
    ["BENCHMARK", "BENCHMARK"],
  ];

  function stripIndexAndSlashes(path) {
    return path.replace(/\/index\.html$/i, "").replace(/^\/+|\/+$/g, "");
  }

  function mapKoToEn(rel) {
    const page = PAGES.find(([ko]) => ko === rel);
    return page ? page[1] : "";
  }

  function mapEnToKo(rel) {
    const page = PAGES.find(([, en]) => en === rel);
    return page ? page[0] : "";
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
