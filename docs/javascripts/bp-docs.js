// Interactive image lightbox zoom and horizontal showcase carousel controls for BuildPali's MkDocs Material docs.
(function () {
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
