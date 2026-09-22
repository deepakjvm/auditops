import { useState } from "react";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { usePwaInstall } from "@/hooks/use-pwa-install";
import {
  Download,
  CheckCircle2,
  Share,
  PlusSquare,
  Smartphone,
  Laptop,
} from "lucide-react";

interface PwaInstallButtonProps {
  className?: string;
  variant?: "default" | "outline" | "secondary" | "ghost";
  size?: "default" | "sm" | "lg";
}

export const PwaInstallButton = ({
  className = "",
  variant = "outline",
  size = "sm",
}: PwaInstallButtonProps) => {
  const { hasPrompt, isInstalled, isIOS, installApp } = usePwaInstall();
  const [showInstructions, setShowInstructions] = useState(false);
  const [installing, setInstalling] = useState(false);

  const handleClick = async () => {
    if (isInstalled) return;

    if (hasPrompt) {
      setInstalling(true);
      try {
        await installApp();
      } finally {
        setInstalling(false);
      }
    } else {
      // For iOS or browsers without native prompt event yet
      setShowInstructions(true);
    }
  };

  if (isInstalled) {
    return (
      <div className={`flex items-center justify-center gap-1.5 py-1.5 px-3 rounded-md bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20 text-xs font-medium ${className}`}>
        <CheckCircle2 className="h-3.5 w-3.5 shrink-0" />
        <span>App Installed & Ready Offline</span>
      </div>
    );
  }

  return (
    <>
      <Button
        type="button"
        variant={variant}
        size={size}
        className={`w-full flex items-center justify-center gap-2 cursor-pointer transition-colors ${className}`}
        onClick={handleClick}
        disabled={installing}
      >
        <Download className="h-3.5 w-3.5 shrink-0 text-primary animate-pulse" />
        <span>{installing ? "Installing..." : "Install App"}</span>
      </Button>

      <Dialog open={showInstructions} onOpenChange={setShowInstructions}>
        <DialogContent className="sm:max-w-md">
          <DialogHeader>
            <DialogTitle className="flex items-center gap-2">
              <Download className="h-5 w-5 text-primary" />
              Install Audit Operations Management
            </DialogTitle>
            <DialogDescription>
              Install this application on your device for offline access and quick home screen launching.
            </DialogDescription>
          </DialogHeader>

          {isIOS ? (
            <div className="space-y-4 py-2 text-sm text-muted-foreground">
              <div className="flex items-start gap-3 p-3 rounded-lg border bg-muted/40">
                <div className="p-2 rounded-md bg-primary/10 text-primary mt-0.5 shrink-0">
                  <Smartphone className="h-4 w-4" />
                </div>
                <div className="space-y-2 text-xs">
                  <p className="font-semibold text-foreground">
                    To install on iOS / iPadOS Safari:
                  </p>
                  <ol className="list-decimal list-inside space-y-1.5 pl-1">
                    <li className="flex items-center gap-1.5">
                      <span>1. Tap the Share button</span>
                      <Share className="h-3.5 w-3.5 inline text-sky-500" />
                      <span>in Safari.</span>
                    </li>
                    <li className="flex items-center gap-1.5">
                      <span>2. Scroll down and tap</span>
                      <strong className="text-foreground inline-flex items-center gap-1">
                        <PlusSquare className="h-3.5 w-3.5" /> Add to Home Screen
                      </strong>
                    </li>
                    <li>
                      <span>3. Tap <strong className="text-foreground">Add</strong> in the top right corner.</span>
                    </li>
                  </ol>
                </div>
              </div>
            </div>
          ) : (
            <div className="space-y-4 py-2 text-sm text-muted-foreground">
              <div className="space-y-3 p-3 rounded-lg border bg-muted/40">
                <div className="flex items-center gap-2 font-semibold text-foreground text-xs">
                  <Laptop className="h-4 w-4 text-primary" />
                  <span>Desktop Chrome / Edge:</span>
                </div>
                <p className="text-xs">
                  Look for the <strong className="text-foreground">Install icon</strong> (computer with a down arrow) in the right side of your browser address bar, or click browser menu (⋮) &rarr; <strong>Install app</strong>.
                </p>
              </div>

              <div className="space-y-3 p-3 rounded-lg border bg-muted/40">
                <div className="flex items-center gap-2 font-semibold text-foreground text-xs">
                  <Smartphone className="h-4 w-4 text-primary" />
                  <span>Android Chrome:</span>
                </div>
                <p className="text-xs">
                  Tap the browser menu (⋮) in the top right corner and choose <strong className="text-foreground">Install app</strong> or <strong className="text-foreground">Add to Home screen</strong>.
                </p>
              </div>
            </div>
          )}

          <div className="flex justify-end pt-2">
            <Button
              type="button"
              variant="default"
              size="sm"
              onClick={() => setShowInstructions(false)}
            >
              Got it
            </Button>
          </div>
        </DialogContent>
      </Dialog>
    </>
  );
};
