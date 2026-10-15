import { useEffect, useState } from "react";
import { apiUrl } from "@/app/dataProvider";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import {
  Card,
  CardContent,
  CardDescription,
  CardFooter,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import {
  CheckCircle2,
  AlertCircle,
  Eye,
  EyeOff,
  Lock,
  ArrowRight,
  Loader2,
  ShieldCheck,
} from "lucide-react";

export const SetPasswordPage = () => {
  const [token, setToken] = useState<string>("");
  const [loading, setLoading] = useState<boolean>(true);
  const [tokenValid, setTokenValid] = useState<boolean>(false);
  const [userInfo, setUserInfo] = useState<{
    email?: string;
    name?: string;
    role?: string;
    type?: string;
  }>({});
  const [tokenError, setTokenError] = useState<string>("");

  const [password, setPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);

  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState("");
  const [setupSuccess, setSetupSuccess] = useState(false);

  // Extract token from query params (works for both /set-password?token=... and /#/set-password?token=...)
  useEffect(() => {
    let extractedToken = "";

    // 1. Check window.location.search (?token=...)
    const searchParams = new URLSearchParams(window.location.search);
    if (searchParams.get("token")) {
      extractedToken = searchParams.get("token") || "";
    }

    // 2. Check hash query string (/#/set-password?token=...)
    if (!extractedToken && window.location.hash.includes("?")) {
      const hashQuery = window.location.hash.split("?")[1];
      const hashParams = new URLSearchParams(hashQuery);
      if (hashParams.get("token")) {
        extractedToken = hashParams.get("token") || "";
      }
    }

    setToken(extractedToken);

    if (!extractedToken) {
      setLoading(false);
      setTokenValid(false);
      setTokenError("No link token found in the URL. Please check the link from your email.");
      return;
    }

    // Verify token with backend
    fetch(`${apiUrl}/auth/verify-invitation?token=${encodeURIComponent(extractedToken)}`)
      .then(async (res) => {
        const data = await res.json();
        if (res.ok && data.valid) {
          setTokenValid(true);
          setUserInfo({
            email: data.email,
            name: data.name,
            role: data.role,
            type: data.type,
          });
        } else {
          setTokenValid(false);
          setTokenError(
            data.message || "This link is invalid or has expired."
          );
        }
      })
      .catch(() => {
        setTokenValid(false);
        setTokenError(
          "Unable to verify invitation token. Please check your network connection and try again."
        );
      })
      .finally(() => {
        setLoading(false);
      });
  }, []);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitError("");

    if (password.length < 6) {
      setSubmitError("Password must be at least 6 characters long.");
      return;
    }

    if (password !== confirmPassword) {
      setSubmitError("Passwords do not match.");
      return;
    }

    setSubmitting(true);
    try {
      const response = await fetch(`${apiUrl}/auth/setup-password`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ token, password }),
      });

      const data = await response.json();
      if (response.ok) {
        setSetupSuccess(true);
        setTimeout(() => {
          window.location.hash = "#/login";
        }, 2500);
      } else {
        setSubmitError(data.message || "Failed to set password. Please try again.");
      }
    } catch {
      setSubmitError("Network error occurred while setting password. Please try again.");
    } finally {
      setSubmitting(false);
    }
  };

  const isMinLength = password.length >= 6;
  const isMatching = password === confirmPassword && confirmPassword.length > 0;
  const canSubmit = isMinLength && isMatching && !submitting;

  return (
    <div className="min-h-screen flex items-center justify-center bg-slate-50 dark:bg-zinc-950 p-4">
      <div className="w-full max-w-md">
        {/* Header Logo */}
        <div className="flex flex-col items-center justify-center space-y-2 mb-6">
          <div className="flex items-center space-x-2">
            <img
              src="/official-website-logo.jpg"
              alt="Adjectus Services"
              className="h-8 w-8 rounded object-contain"
            />
            <span className="text-xl font-bold tracking-tight text-slate-900 dark:text-white">
              AuditOps
            </span>
          </div>
          <p className="text-xs text-muted-foreground uppercase tracking-wider">
            Adjectus Operations Portal
          </p>
        </div>

        {/* Loading State */}
        {loading && (
          <Card className="shadow-lg border-border">
            <CardContent className="pt-8 pb-8 flex flex-col items-center justify-center space-y-4">
              <Loader2 className="h-8 w-8 animate-spin text-slate-900 dark:text-slate-100" />
              <p className="text-sm text-muted-foreground">
                Verifying your invitation link...
              </p>
            </CardContent>
          </Card>
        )}

        {/* Invalid or Expired Token */}
        {!loading && !tokenValid && (
          <Card className="shadow-lg border-border">
            <CardHeader className="text-center pb-2">
              <div className="mx-auto w-12 h-12 rounded-full bg-red-100 dark:bg-red-950/50 flex items-center justify-center mb-2">
                <AlertCircle className="h-6 w-6 text-red-600 dark:text-red-400" />
              </div>
              <CardTitle className="text-xl">Invalid Invitation Link</CardTitle>
              <CardDescription className="text-sm mt-1">
                {tokenError}
              </CardDescription>
            </CardHeader>
            <CardContent className="pt-4 space-y-3">
              <p className="text-xs text-muted-foreground text-center">
                Invitation links are single-use and expire after 48 hours for security reasons.
                If your link has expired, you can request a new setup link from the sign-in page.
              </p>
            </CardContent>
            <CardFooter className="flex flex-col space-y-2">
              <Button
                className="w-full cursor-pointer"
                onClick={() => {
                  window.location.hash = "#/login";
                }}
              >
                Go to Sign in
              </Button>
            </CardFooter>
          </Card>
        )}

        {/* Success State */}
        {!loading && tokenValid && setupSuccess && (
          <Card className="shadow-lg border-border">
            <CardHeader className="text-center pb-2">
              <div className="mx-auto w-12 h-12 rounded-full bg-emerald-100 dark:bg-emerald-950/50 flex items-center justify-center mb-2">
                <CheckCircle2 className="h-6 w-6 text-emerald-600 dark:text-emerald-400" />
              </div>
              <CardTitle className="text-xl">
                {userInfo.type === "RESET"
                  ? "Password Reset Successfully!"
                  : "Password Set Successfully!"}
              </CardTitle>
              <CardDescription className="text-sm mt-1">
                {userInfo.type === "RESET"
                  ? "Your password has been updated. Redirecting you to sign in..."
                  : "Your account is now activated. Redirecting you to sign in..."}
              </CardDescription>
            </CardHeader>
            <CardContent className="pt-4 pb-2 text-center">
              <div className="flex items-center justify-center space-x-2 text-sm text-muted-foreground">
                <Loader2 className="h-4 w-4 animate-spin" />
                <span>Redirecting in a moment...</span>
              </div>
            </CardContent>
            <CardFooter>
              <Button
                className="w-full cursor-pointer"
                onClick={() => {
                  window.location.hash = "#/login";
                }}
              >
                Sign in now <ArrowRight className="ml-2 h-4 w-4" />
              </Button>
            </CardFooter>
          </Card>
        )}

        {/* Set / Reset Password Form */}
        {!loading && tokenValid && !setupSuccess && (
          <Card className="shadow-lg border-border">
            <CardHeader>
              <div className="flex items-center space-x-2 text-slate-700 dark:text-slate-300 mb-1">
                <ShieldCheck className="h-5 w-5 text-emerald-600" />
                <span className="text-xs font-semibold uppercase tracking-wider">
                  {userInfo.type === "RESET" ? "Password Reset" : "Account Activation"}
                </span>
              </div>
              <CardTitle className="text-xl font-bold">
                {userInfo.type === "RESET" ? "Reset Your Password" : "Set Up Your Password"}
              </CardTitle>
              <CardDescription>
                {userInfo.name ? (
                  <span>
                    Welcome, <strong>{userInfo.name}</strong> ({userInfo.email})
                  </span>
                ) : (
                  <span>Enter a new password for {userInfo.email}</span>
                )}
              </CardDescription>
            </CardHeader>

            <form onSubmit={handleSubmit}>
              <CardContent className="space-y-4">
                {submitError && (
                  <div className="p-3 text-xs bg-red-50 dark:bg-red-950/40 border border-red-200 dark:border-red-900 text-red-700 dark:text-red-300 rounded flex items-center space-x-2">
                    <AlertCircle className="h-4 w-4 shrink-0" />
                    <span>{submitError}</span>
                  </div>
                )}

                <div className="space-y-1.5">
                  <Label htmlFor="password">New Password</Label>
                  <div className="relative">
                    <Input
                      id="password"
                      type={showPassword ? "text" : "password"}
                      value={password}
                      onChange={(e) => setPassword(e.target.value)}
                      placeholder="Enter minimum 6 characters"
                      required
                      autoFocus
                      className="pr-10"
                    />
                    <button
                      type="button"
                      onClick={() => setShowPassword(!showPassword)}
                      className="absolute right-2.5 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600 dark:hover:text-slate-200"
                    >
                      {showPassword ? (
                        <EyeOff className="h-4 w-4" />
                      ) : (
                        <Eye className="h-4 w-4" />
                      )}
                    </button>
                  </div>
                </div>

                <div className="space-y-1.5">
                  <Label htmlFor="confirmPassword">Confirm Password</Label>
                  <div className="relative">
                    <Input
                      id="confirmPassword"
                      type={showConfirmPassword ? "text" : "password"}
                      value={confirmPassword}
                      onChange={(e) => setConfirmPassword(e.target.value)}
                      placeholder="Re-enter your password"
                      required
                      className="pr-10"
                    />
                    <button
                      type="button"
                      onClick={() => setShowConfirmPassword(!showConfirmPassword)}
                      className="absolute right-2.5 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600 dark:hover:text-slate-200"
                    >
                      {showConfirmPassword ? (
                        <EyeOff className="h-4 w-4" />
                      ) : (
                        <Eye className="h-4 w-4" />
                      )}
                    </button>
                  </div>
                </div>

                {/* Validation indicators */}
                <div className="space-y-1 pt-1 text-xs">
                  <div className="flex items-center space-x-1.5 text-muted-foreground">
                    <CheckCircle2
                      className={`h-3.5 w-3.5 ${
                        isMinLength ? "text-emerald-600" : "text-slate-300 dark:text-zinc-700"
                      }`}
                    />
                    <span className={isMinLength ? "text-emerald-700 dark:text-emerald-400 font-medium" : ""}>
                      At least 6 characters
                    </span>
                  </div>
                  <div className="flex items-center space-x-1.5 text-muted-foreground">
                    <CheckCircle2
                      className={`h-3.5 w-3.5 ${
                        isMatching ? "text-emerald-600" : "text-slate-300 dark:text-zinc-700"
                      }`}
                    />
                    <span className={isMatching ? "text-emerald-700 dark:text-emerald-400 font-medium" : ""}>
                      Passwords match
                    </span>
                  </div>
                </div>
              </CardContent>

              <CardFooter className="flex flex-col space-y-2">
                <Button
                  type="submit"
                  disabled={!canSubmit}
                  className="w-full cursor-pointer"
                >
                  {submitting ? (
                    <>
                      <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                      Saving password...
                    </>
                  ) : (
                    <>
                      <Lock className="mr-2 h-4 w-4" />
                      {userInfo.type === "RESET"
                        ? "Reset Password & Sign In"
                        : "Activate Account & Set Password"}
                    </>
                  )}
                </Button>
                <Button
                  type="button"
                  variant="ghost"
                  className="w-full text-xs text-muted-foreground hover:text-foreground cursor-pointer"
                  onClick={() => {
                    window.location.hash = "#/login";
                  }}
                >
                  Cancel and return to Sign In
                </Button>
              </CardFooter>
            </form>
          </Card>
        )}
      </div>
    </div>
  );
};
