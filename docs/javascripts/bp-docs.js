// Interactive image lightbox zoom, showcase carousel controls, and 1:1 bilingual language switcher for BuildPali's MkDocs Material docs.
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

    // Remember configured base paths once so SPA navigation can recompute cleanly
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

  function initLightbox() {
    let modal = document.getElementById("bp-lightbox");
    if (!modal) {
      modal = document.createElement("div");
      modal.id = "bp-lightbox";
      modal.className = "bp-lightbox";
      modal.setAttribute("role", "dialog");
      modal.setAttribute("aria-modal", "true");
      modal.innerHTML =
        '<button type="button" class="bp-lightbox-close" aria-label="Close">&times;</button>' +
        '<div class="bp-lightbox-stage"><img alt="" /><p class="bp-lightbox-caption"></p></div>';
      document.body.appendChild(modal);

      const close = () => modal.classList.remove("is-open");
      modal.querySelector(".bp-lightbox-close").addEventListener("click", close);
      modal.addEventListener("click", (e) => {
        if (e.target === modal) close();
      });
      document.addEventListener("keydown", (e) => {
        if (e.key === "Escape" && modal.classList.contains("is-open")) close();
      });
    }

    const modalImg = modal.querySelector("img");
    const modalCap = modal.querySelector(".bp-lightbox-caption");

    document
      .querySelectorAll(
        ".bp-shot img, .bp-scroll-frame img, .bp-carousel img, .bp-gallery img, .bp-symmetry img, .bp-panel-scroll img, .bp-panel-shelf img"
      )
      .forEach((img) => {
        if (img.dataset.bpZoomBound) return;
        img.dataset.bpZoomBound = "1";
        img.classList.add("bp-zoomable");
        img.addEventListener("click", () => {
          modalImg.src = img.currentSrc || img.src;
          modalImg.alt = img.alt || "";
          const isTall = img.naturalHeight > img.naturalWidth * 1.8;
          modal.classList.toggle("is-tall", isTall);
          const fig = img.closest("figure");
          const cap = fig ? fig.querySelector("figcaption") : null;
          modalCap.textContent = cap ? cap.textContent.trim() : img.alt || "";
          modal.classList.add("is-open");
          const stage = modal.querySelector(".bp-lightbox-stage");
          if (stage) stage.scrollTop = 0;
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
