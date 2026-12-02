/**
 * Enhances all AG Grid instances with a synchronized top horizontal scrollbar (Option 1).
 * Both top and bottom scrollbars remain available and stay in sync.
 */

export function initAgGridTopScroll() {
  if (typeof window === "undefined" || typeof document === "undefined") {
    return;
  }

  const processedWrappers = new WeakSet<HTMLElement>();

  function attachToWrapper(wrapper: HTMLElement) {
    if (processedWrappers.has(wrapper)) return;

    // Check if bottom scrollbar components already exist
    const bottomScroll = wrapper.querySelector(".ag-body-horizontal-scroll") as HTMLElement | null;
    const bottomViewport = wrapper.querySelector(".ag-body-horizontal-scroll-viewport") as HTMLElement | null;
    const bottomContainer = wrapper.querySelector(".ag-body-horizontal-scroll-container") as HTMLElement | null;
    const wrapperBody = wrapper.querySelector(".ag-root-wrapper-body") as HTMLElement | null;

    if (!bottomScroll || !bottomViewport || !bottomContainer || !wrapperBody) {
      // Internal DOM not fully ready yet, observe until ready
      const initObserver = new MutationObserver(() => {
        if (
          wrapper.querySelector(".ag-body-horizontal-scroll") &&
          wrapper.querySelector(".ag-body-horizontal-scroll-viewport") &&
          wrapper.querySelector(".ag-body-horizontal-scroll-container") &&
          wrapper.querySelector(".ag-root-wrapper-body")
        ) {
          initObserver.disconnect();
          setupTopScroll(wrapper);
        }
      });
      initObserver.observe(wrapper, { childList: true, subtree: true });
      return;
    }

    setupTopScroll(wrapper);
  }

  function setupTopScroll(wrapper: HTMLElement) {
    if (processedWrappers.has(wrapper)) return;
    processedWrappers.add(wrapper);

    const bottomScroll = wrapper.querySelector(".ag-body-horizontal-scroll") as HTMLElement | null;
    const bottomViewport = wrapper.querySelector(".ag-body-horizontal-scroll-viewport") as HTMLElement | null;
    const bottomContainer = wrapper.querySelector(".ag-body-horizontal-scroll-container") as HTMLElement | null;
    const bottomEndSpacer = wrapper.querySelector(".ag-body-horizontal-scroll-end-spacer") as HTMLElement | null;
    const wrapperBody = wrapper.querySelector(".ag-root-wrapper-body") as HTMLElement | null;
    const gridViewport = wrapper.querySelector(
      ".ag-grid-viewport, .ag-center-cols-viewport, .ag-body-viewport"
    ) as HTMLElement | null;

    if (!bottomScroll || !bottomViewport || !bottomContainer || !wrapperBody) return;

    // Create top scroll elements
    const topScroll = document.createElement("div");
    topScroll.className = "ag-top-horizontal-scroll";
    topScroll.setAttribute("aria-hidden", "true");

    const topViewport = document.createElement("div");
    topViewport.className = "ag-top-horizontal-scroll-viewport";

    const topContainer = document.createElement("div");
    topContainer.className = "ag-top-horizontal-scroll-container";

    const topEndSpacer = document.createElement("div");
    topEndSpacer.className = "ag-top-horizontal-scroll-end-spacer";

    topViewport.appendChild(topContainer);
    topScroll.appendChild(topViewport);
    topScroll.appendChild(topEndSpacer);

    // Insert right above the grid wrapper body
    wrapper.insertBefore(topScroll, wrapperBody);

    let activeLeader: "top" | "bottom" | null = null;
    let clearLeaderTimer: number | null = null;

    const claimLeader = (side: "top" | "bottom") => {
      activeLeader = side;
      if (clearLeaderTimer !== null) {
        window.clearTimeout(clearLeaderTimer);
      }
      clearLeaderTimer = window.setTimeout(() => {
        activeLeader = null;
        clearLeaderTimer = null;
      }, 120);
    };

    const claimTop = () => claimLeader("top");
    const claimBottom = () => claimLeader("bottom");

    // Scroll top -> bottom & grid (ignore echoes while bottom/grid is leading)
    const onTopScroll = () => {
      if (activeLeader === "bottom") return;
      claimLeader("top");
      const nextLeft = topViewport.scrollLeft;
      if (Math.abs(bottomViewport.scrollLeft - nextLeft) >= 1) {
        bottomViewport.scrollLeft = nextLeft;
      }
      if (gridViewport && Math.abs(gridViewport.scrollLeft - nextLeft) >= 1) {
        gridViewport.scrollLeft = nextLeft;
      }
    };

    // Scroll bottom or grid -> top using the actual scrolled element's position
    const onBottomOrGridScroll = (event: Event) => {
      if (activeLeader === "top") return;
      const source = event.currentTarget as HTMLElement | null;
      if (!source) return;
      claimLeader("bottom");
      const nextLeft = source.scrollLeft;
      if (Math.abs(topViewport.scrollLeft - nextLeft) >= 1) {
        topViewport.scrollLeft = nextLeft;
      }
    };

    topViewport.addEventListener("pointerdown", claimTop, { passive: true });
    topViewport.addEventListener("wheel", claimTop, { passive: true });
    topViewport.addEventListener("touchstart", claimTop, { passive: true });
    topViewport.addEventListener("scroll", onTopScroll, { passive: true });

    bottomViewport.addEventListener("pointerdown", claimBottom, { passive: true });
    bottomViewport.addEventListener("wheel", claimBottom, { passive: true });
    bottomViewport.addEventListener("touchstart", claimBottom, { passive: true });
    bottomViewport.addEventListener("scroll", onBottomOrGridScroll, { passive: true });

    if (gridViewport) {
      gridViewport.addEventListener("pointerdown", claimBottom, { passive: true });
      gridViewport.addEventListener("wheel", claimBottom, { passive: true });
      gridViewport.addEventListener("touchstart", claimBottom, { passive: true });
      gridViewport.addEventListener("scroll", onBottomOrGridScroll, { passive: true });
    }

    // Synchronize widths, spacers, and visibility
    const syncLayout = () => {
      if (!document.body.contains(wrapper)) return;

      const hasHorizontalOverflow = bottomViewport.scrollWidth > bottomViewport.clientWidth + 2;
      const isBottomDisplayed = bottomScroll.style.display !== "none" && bottomScroll.offsetHeight > 0;

      // Show top scrollbar whenever horizontal scrolling is available
      if (hasHorizontalOverflow && isBottomDisplayed) {
        topScroll.style.display = "flex";
        const height = bottomScroll.offsetHeight || 12;
        topScroll.style.height = `${height}px`;

        const scrollWidth = bottomContainer.style.width || `${bottomViewport.scrollWidth}px`;
        topContainer.style.width = scrollWidth;

        if (bottomEndSpacer) {
          const spacerWidth = bottomEndSpacer.style.width || `${bottomEndSpacer.offsetWidth}px`;
          topEndSpacer.style.width = spacerWidth;
          topEndSpacer.style.display = bottomEndSpacer.style.display;
        }

        if (activeLeader === null && Math.abs(topViewport.scrollLeft - bottomViewport.scrollLeft) > 1) {
          claimLeader("bottom");
          topViewport.scrollLeft = bottomViewport.scrollLeft;
        }
      } else {
        topScroll.style.display = "none";
      }
    };

    // Observers to track dynamic column resizing, data updates, and visibility changes
    const resizeObserver = new ResizeObserver(() => {
      syncLayout();
    });
    resizeObserver.observe(bottomViewport);
    resizeObserver.observe(bottomContainer);
    resizeObserver.observe(wrapper);
    if (bottomEndSpacer) {
      resizeObserver.observe(bottomEndSpacer);
    }

    const mutationObserver = new MutationObserver(() => {
      syncLayout();
    });
    mutationObserver.observe(bottomScroll, {
      attributes: true,
      attributeFilter: ["style", "class"],
    });

    // Initial sync
    syncLayout();

    // Clean up when wrapper is detached from DOM
    const removalObserver = new MutationObserver(() => {
      if (!document.body.contains(wrapper)) {
        removalObserver.disconnect();
        resizeObserver.disconnect();
        mutationObserver.disconnect();
        if (clearLeaderTimer !== null) {
          window.clearTimeout(clearLeaderTimer);
          clearLeaderTimer = null;
        }
        topViewport.removeEventListener("pointerdown", claimTop);
        topViewport.removeEventListener("wheel", claimTop);
        topViewport.removeEventListener("touchstart", claimTop);
        topViewport.removeEventListener("scroll", onTopScroll);

        bottomViewport.removeEventListener("pointerdown", claimBottom);
        bottomViewport.removeEventListener("wheel", claimBottom);
        bottomViewport.removeEventListener("touchstart", claimBottom);
        bottomViewport.removeEventListener("scroll", onBottomOrGridScroll);

        if (gridViewport) {
          gridViewport.removeEventListener("pointerdown", claimBottom);
          gridViewport.removeEventListener("wheel", claimBottom);
          gridViewport.removeEventListener("touchstart", claimBottom);
          gridViewport.removeEventListener("scroll", onBottomOrGridScroll);
        }
      }
    });
    removalObserver.observe(document.body, { childList: true, subtree: true });
  }

  // Scan existing grids
  function scanExisting() {
    document.querySelectorAll<HTMLElement>(".ag-root-wrapper").forEach((el) => {
      attachToWrapper(el);
    });
  }

  // Observe newly mounted grids
  const docObserver = new MutationObserver((mutations) => {
    for (const mutation of mutations) {
      for (let i = 0; i < mutation.addedNodes.length; i++) {
        const node = mutation.addedNodes[i];
        if (node.nodeType === Node.ELEMENT_NODE) {
          const el = node as HTMLElement;
          if (el.classList?.contains("ag-root-wrapper")) {
            attachToWrapper(el);
          } else {
            const wrappers = el.querySelectorAll<HTMLElement>(".ag-root-wrapper");
            wrappers.forEach((w) => attachToWrapper(w));
          }
        }
      }
    }
  });

  if (document.readyState === "loading") {
    document.addEventListener(
      "DOMContentLoaded",
      () => {
        docObserver.observe(document.body, { childList: true, subtree: true });
        scanExisting();
      },
      { once: true }
    );
  } else {
    docObserver.observe(document.body, { childList: true, subtree: true });
    scanExisting();
  }
}
