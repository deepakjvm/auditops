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
  Mail,
  Sparkles,
  ArrowLeft,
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

  // Email request mode states (when no token in URL)
  const [hasTokenInUrl, setHasTokenInUrl] = useState<boolean>(false);
  const [requestEmail, setRequestEmail] = useState("");
  const [requestLoading, setRequestLoading] = useState(false);
  const [requestSuccess, setRequestSuccess] = useState(false);
  const [requestError, setRequestError] = useState("");

  // Password setting states (when token is valid)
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

    if (extractedToken) {
      setHasTokenInUrl(true);
      setToken(extractedToken);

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
            setTokenError(data.message || "This password setup link is invalid or has expired.");
          }
        })
        .catch(() => {
          setTokenValid(false);
          setTokenError(
            "Unable to verify link. Please check your network connection and try again."
          );
        })
        .finally(() => {
          setLoading(false);
        });
    } else {
      // No token in URL -> Render email request page for initial password setup
      setHasTokenInUrl(false);
      setLoading(false);
    }
  }, []);

  // Handle requesting a setup link via email
  const handleRequestSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const cleanEmail = requestEmail.trim();
    if (!cleanEmail) return;

    setRequestLoading(true);
    setRequestError("");
    setRequestSuccess(false);

    try {
      const res = await fetch(`${apiUrl}/auth/invite`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ email: cleanEmail }),
      });

      let errorText = "";
      try {
        const text = await res.text();
        if (text) {
          try {
            const data = JSON.parse(text);
            errorText = data.message || data.error || text;
          } catch {
            errorText = text;
          }
        }
      } catch {
        errorText = "";
      }

      if (res.ok) {
        setRequestSuccess(true);
      } else if (res.status === 404) {
        setRequestError(
          errorText ||
            `No registered account found with email "${cleanEmail}". Please contact your Project Manager or the Business Head at bh1@example.com.`
        );
      } else {
        setRequestError(
          errorText || "Failed to send password setup link. Please verify your email and try again."
        );
      }
    } catch {
      setRequestError("Network error occurred. Please check your connection and try again.");
    } finally {
      setRequestLoading(false);
    }
  };

  // Handle setting password with token
  const handlePasswordSubmit = async (e: React.FormEvent) => {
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
              src={`${import.meta.env.BASE_URL}official-website-logo.jpg`}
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
                Verifying your password setup link...
              </p>
            </CardContent>
          </Card>
        )}

        {/* 1. Request Password Setup Link (NO TOKEN IN URL) */}
        {!loading && !hasTokenInUrl && (
          <Card className="shadow-lg border-border">
            <CardHeader>
              <div className="flex items-center space-x-2 text-slate-700 dark:text-slate-300 mb-1">
                <Sparkles className="h-5 w-5 text-emerald-600 dark:text-emerald-400" />
                <span className="text-xs font-semibold uppercase tracking-wider">
                  First Time Setup
                </span>
              </div>
              <CardTitle className="text-xl font-bold">Set Up Your Password</CardTitle>
              <CardDescription>
                First time logging in? Enter your registered email address to receive a secure link
                to set your password and activate your account.
              </CardDescription>
            </CardHeader>

            {requestSuccess ? (
              <div className="p-6 pt-0 space-y-4">
                <div className="p-4 bg-emerald-50 dark:bg-emerald-950/40 border border-emerald-200 dark:border-emerald-900 rounded-lg text-emerald-800 dark:text-emerald-200 text-sm space-y-2">
                  <div className="flex items-center space-x-2 font-semibold">
                    <CheckCircle2 className="h-5 w-5 text-emerald-600 dark:text-emerald-400 shrink-0" />
                    <span>Setup Link Sent!</span>
                  </div>
                  <p className="text-xs text-emerald-700 dark:text-emerald-300">
                    A password setup link has been sent to <strong>{requestEmail}</strong>. Please
                    check your inbox and click the link to create your password and activate your
                    account.
                  </p>
                </div>

                <Button
                  type="button"
                  className="w-full cursor-pointer"
                  onClick={() => {
                    window.location.hash = "#/login";
                  }}
                >
                  <ArrowLeft className="mr-2 h-4 w-4" /> Back to Sign in
                </Button>
              </div>
            ) : (
              <form onSubmit={handleRequestSubmit}>
                <CardContent className="space-y-4">
                  {requestError && (
                    requestError.toLowerCase().includes("forgot password") ? (
                      <div className="p-4 bg-amber-50 dark:bg-amber-950/40 border border-amber-300 dark:border-amber-800 rounded-lg text-amber-950 dark:text-amber-200 text-xs space-y-2.5">
                        <div className="flex items-center space-x-2 font-semibold text-sm text-amber-900 dark:text-amber-100">
                          <Lock className="h-4 w-4 text-amber-600 dark:text-amber-400 shrink-0" />
                          <span>Password Already Set</span>
                        </div>
                        <p className="leading-relaxed">
                          {requestError}
                        </p>
                        <div className="pt-1">
                          <a
                            href="#/forgot-password"
                            className="inline-flex items-center justify-center w-full px-3 py-2 text-xs font-semibold rounded bg-amber-600 hover:bg-amber-700 text-white shadow-sm transition-colors"
                          >
                            <Lock className="mr-1.5 h-3.5 w-3.5" /> Go to Forgot Password Page
                          </a>
                        </div>
                      </div>
                    ) : (
                      <div className="p-3 text-xs bg-red-50 dark:bg-red-950/40 border border-red-200 dark:border-red-900 text-red-700 dark:text-red-300 rounded space-y-1.5">
                        <div className="flex items-start space-x-2">
                          <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" />
                          <div className="leading-relaxed">{requestError}</div>
                        </div>
                        {requestError.includes("bh1@example.com") && (
                          <div className="pl-6 pt-1">
                            <a
                              href={`mailto:bh1@example.com?subject=Account%20Setup%20Request%20-%20AuditOps&body=Hi%20Shravan,%0D%0A%0D%0AI%20am%20trying%20to%20set%20up%20my%20password%20for%20AuditOps%20with%20email%20${encodeURIComponent(
                                requestEmail
                              )},%20but%20my%20account%20was%20not%20found.%20Could%20you%20please%20help%20add%20my%20account?%0D%0A%0D%0AThank%20you.`}
                              className="font-medium underline hover:text-red-900 dark:hover:text-red-200 inline-flex items-center gap-1"
                            >
                              <Mail className="h-3 w-3" /> Email Business Head (bh1@example.com)
                            </a>
                          </div>
                        )}
                      </div>
                    )
                  )}

                  <div className="space-y-1.5">
                    <Label htmlFor="setup-email">Registered Email</Label>
                    <Input
                      id="setup-email"
                      type="email"
                      value={requestEmail}
                      onChange={(e) => setRequestEmail(e.target.value)}
                      placeholder="your.email@adjectus.com"
                      required
                      autoFocus
                    />
                    <p className="text-[11px] text-muted-foreground">
                      Use the email address registered with your auditor or manager profile.
                    </p>
                  </div>
                </CardContent>

                <CardFooter className="flex flex-col space-y-3">
                  <Button
                    type="submit"
                    className="w-full cursor-pointer bg-emerald-600 hover:bg-emerald-700 text-white"
                    disabled={requestLoading || !requestEmail.trim()}
                  >
                    {requestLoading ? (
                      <>
                        <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                        Sending setup link...
                      </>
                    ) : (
                      <>
                        <Mail className="mr-2 h-4 w-4" />
                        Send Password Setup Link
                      </>
                    )}
                  </Button>

                  <div className="flex items-center justify-between w-full pt-2 border-t border-border/60 text-xs">
                    <a
                      href="#/login"
                      className="text-muted-foreground hover:text-foreground inline-flex items-center gap-1"
                    >
                      <ArrowLeft className="h-3.5 w-3.5" /> Back to Sign in
                    </a>
                    <a
                      href="#/forgot-password"
                      className="text-sky-600 dark:text-sky-400 font-medium hover:underline"
                    >
                      Forgot existing password?
                    </a>
                  </div>
                </CardFooter>
              </form>
            )}
          </Card>
        )}

        {/* 2. Invalid or Expired Token (WHEN TOKEN IN URL WAS INVALID) */}
        {!loading && hasTokenInUrl && !tokenValid && (
          <Card className="shadow-lg border-border">
            <CardHeader className="text-center pb-2">
              <div className="mx-auto w-12 h-12 rounded-full bg-red-100 dark:bg-red-950/50 flex items-center justify-center mb-2">
                <AlertCircle className="h-6 w-6 text-red-600 dark:text-red-400" />
              </div>
              <CardTitle className="text-xl">Invalid Setup Link</CardTitle>
              <CardDescription className="text-sm mt-1">{tokenError}</CardDescription>
            </CardHeader>
            <CardContent className="pt-4 space-y-3">
              <p className="text-xs text-muted-foreground text-center">
                Password setup links are single-use and expire after 48 hours for security reasons.
                You can request a new setup link below.
              </p>
            </CardContent>
            <CardFooter className="flex flex-col space-y-2">
              <Button
                className="w-full cursor-pointer"
                onClick={() => {
                  setHasTokenInUrl(false);
                  setRequestSuccess(false);
                  setRequestError("");
                }}
              >
                Request New Setup Link
              </Button>
              <Button
                variant="ghost"
                className="w-full text-xs text-muted-foreground cursor-pointer"
                onClick={() => {
                  window.location.hash = "#/login";
                }}
              >
                Back to Sign in
              </Button>
            </CardFooter>
          </Card>
        )}

        {/* 3. Password Set Success */}
        {!loading && hasTokenInUrl && tokenValid && setupSuccess && (
          <Card className="shadow-lg border-border">
            <CardHeader className="text-center pb-2">
              <div className="mx-auto w-12 h-12 rounded-full bg-emerald-100 dark:bg-emerald-950/50 flex items-center justify-center mb-2">
                <CheckCircle2 className="h-6 w-6 text-emerald-600 dark:text-emerald-400" />
              </div>
              <CardTitle className="text-xl">Password Set Successfully!</CardTitle>
              <CardDescription className="text-sm mt-1">
                Your account is now activated. Redirecting you to sign in...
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

        {/* 4. Set Password Form (TOKEN IS VALID) */}
        {!loading && hasTokenInUrl && tokenValid && !setupSuccess && (
          <Card className="shadow-lg border-border">
            <CardHeader>
              <div className="flex items-center space-x-2 text-slate-700 dark:text-slate-300 mb-1">
                <ShieldCheck className="h-5 w-5 text-emerald-600" />
                <span className="text-xs font-semibold uppercase tracking-wider">
                  Account Activation
                </span>
              </div>
              <CardTitle className="text-xl font-bold">Set Up Your Password</CardTitle>
              <CardDescription>
                {userInfo.name ? (
                  <span>
                    Welcome, <strong>{userInfo.name}</strong> ({userInfo.email})
                  </span>
                ) : (
                  <span>Create a password for {userInfo.email}</span>
                )}
              </CardDescription>
            </CardHeader>

            <form onSubmit={handlePasswordSubmit}>
              <CardContent className="space-y-4">
                {submitError && (
                  <div className="p-3 text-xs bg-red-50 dark:bg-red-950/40 border border-red-200 dark:border-red-900 text-red-700 dark:text-red-300 rounded flex items-center space-x-2">
                    <AlertCircle className="h-4 w-4 shrink-0" />
                    <span>{submitError}</span>
                  </div>
                )}

                <div className="space-y-1.5">
                  <Label htmlFor="new-password">New Password</Label>
                  <div className="relative">
                    <Input
                      id="new-password"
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
                  <Label htmlFor="new-confirm-password">Confirm Password</Label>
                  <div className="relative">
                    <Input
                      id="new-confirm-password"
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
                  className="w-full cursor-pointer bg-emerald-600 hover:bg-emerald-700 text-white"
                >
                  {submitting ? (
                    <>
                      <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                      Setting password...
                    </>
                  ) : (
                    <>
                      <Lock className="mr-2 h-4 w-4" />
                      Activate Account & Set Password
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
