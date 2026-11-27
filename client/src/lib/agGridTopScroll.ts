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
    const gridViewport = wrapper.querySelector(".ag-grid-viewport, .ag-body-viewport") as HTMLElement | null;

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

    let isSyncing = false;

    // Scroll top -> bottom & grid
    const onTopScroll = () => {
      if (isSyncing) return;
      isSyncing = true;
      bottomViewport.scrollLeft = topViewport.scrollLeft;
      bottomViewport.dispatchEvent(new Event("scroll"));
      if (gridViewport && gridViewport.scrollLeft !== topViewport.scrollLeft) {
        gridViewport.scrollLeft = topViewport.scrollLeft;
      }
      requestAnimationFrame(() => {
        isSyncing = false;
      });
    };

    // Scroll bottom/grid -> top
    const onBottomScroll = () => {
      if (isSyncing) return;
      isSyncing = true;
      topViewport.scrollLeft = bottomViewport.scrollLeft;
      requestAnimationFrame(() => {
        isSyncing = false;
      });
    };

    topViewport.addEventListener("scroll", onTopScroll, { passive: true });
    bottomViewport.addEventListener("scroll", onBottomScroll, { passive: true });
    if (gridViewport) {
      gridViewport.addEventListener("scroll", onBottomScroll, { passive: true });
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

        if (!isSyncing && Math.abs(topViewport.scrollLeft - bottomViewport.scrollLeft) > 1) {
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
        topViewport.removeEventListener("scroll", onTopScroll);
        bottomViewport.removeEventListener("scroll", onBottomScroll);
        if (gridViewport) {
          gridViewport.removeEventListener("scroll", onBottomScroll);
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
