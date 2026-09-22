import { useState, useEffect, useCallback } from "react";

export interface BeforeInstallPromptEvent extends Event {
  readonly platforms: string[];
  readonly userChoice: Promise<{
    outcome: "accepted" | "dismissed";
    platform: string;
  }>;
  prompt(): Promise<void>;
}

// Module-level cache to catch beforeinstallprompt even before components mount
let deferredPromptGlobal: BeforeInstallPromptEvent | null = null;

if (typeof window !== "undefined") {
  window.addEventListener("beforeinstallprompt", (e) => {
    e.preventDefault();
    deferredPromptGlobal = e as BeforeInstallPromptEvent;
    window.dispatchEvent(new CustomEvent("pwa-prompt-captured"));
  });

  window.addEventListener("appinstalled", () => {
    deferredPromptGlobal = null;
    window.dispatchEvent(new CustomEvent("pwa-installed-event"));
  });
}

export function usePwaInstall() {
  const [deferredPrompt, setDeferredPrompt] = useState<BeforeInstallPromptEvent | null>(
    () => deferredPromptGlobal
  );
  const [isInstalled, setIsInstalled] = useState<boolean>(() => {
    if (typeof window === "undefined") return false;
    return (
      window.matchMedia("(display-mode: standalone)").matches ||
      (window.navigator as unknown as { standalone?: boolean }).standalone === true
    );
  });
  const [isIOS, setIsIOS] = useState<boolean>(false);

  useEffect(() => {
    if (typeof window === "undefined") return;

    // Check if standalone
    const checkStandalone = () => {
      const isStandalone =
        window.matchMedia("(display-mode: standalone)").matches ||
        (window.navigator as unknown as { standalone?: boolean }).standalone === true;
      setIsInstalled(isStandalone);
    };

    // Check if iOS / iPadOS
    const ua = window.navigator.userAgent.toLowerCase();
    const isIosDevice =
      /iphone|ipad|ipod/.test(ua) ||
      (window.navigator.platform === "MacIntel" && window.navigator.maxTouchPoints > 1);
    setIsIOS(isIosDevice);

    const handleBeforeInstall = (e: Event) => {
      e.preventDefault();
      deferredPromptGlobal = e as BeforeInstallPromptEvent;
      setDeferredPrompt(deferredPromptGlobal);
    };

    const handlePromptCaptured = () => {
      setDeferredPrompt(deferredPromptGlobal);
    };

    const handleAppInstalled = () => {
      setIsInstalled(true);
      deferredPromptGlobal = null;
      setDeferredPrompt(null);
    };

    const mediaQuery = window.matchMedia("(display-mode: standalone)");
    const handleMediaChange = (e: MediaQueryListEvent) => {
      setIsInstalled(e.matches);
    };

    window.addEventListener("beforeinstallprompt", handleBeforeInstall);
    window.addEventListener("pwa-prompt-captured", handlePromptCaptured);
    window.addEventListener("appinstalled", handleAppInstalled);
    window.addEventListener("pwa-installed-event", handleAppInstalled);
    mediaQuery.addEventListener("change", handleMediaChange);

    checkStandalone();

    return () => {
      window.removeEventListener("beforeinstallprompt", handleBeforeInstall);
      window.removeEventListener("pwa-prompt-captured", handlePromptCaptured);
      window.removeEventListener("appinstalled", handleAppInstalled);
      window.removeEventListener("pwa-installed-event", handleAppInstalled);
      mediaQuery.removeEventListener("change", handleMediaChange);
    };
  }, []);

  const installApp = useCallback(async (): Promise<boolean> => {
    const promptEvent = deferredPrompt || deferredPromptGlobal;
    if (!promptEvent) {
      return false;
    }

    try {
      await promptEvent.prompt();
      const choice = await promptEvent.userChoice;
      if (choice.outcome === "accepted") {
        deferredPromptGlobal = null;
        setDeferredPrompt(null);
        setIsInstalled(true);
        return true;
      }
      return false;
    } catch (err) {
      console.error("PWA install error:", err);
      return false;
    }
  }, [deferredPrompt]);

  const hasPrompt = Boolean(deferredPrompt || deferredPromptGlobal);

  return {
    isInstallable: hasPrompt || (!isInstalled && isIOS),
    hasPrompt,
    isInstalled,
    isIOS,
    installApp,
  };
}
