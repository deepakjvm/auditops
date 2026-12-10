import { useState } from "react";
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
  KeyRound,
  Mail,
  Loader2,
  ArrowLeft,
  Sparkles,
} from "lucide-react";

export const ForgotPasswordPage = () => {
  const [email, setEmail] = useState("");
  const [loading, setLoading] = useState(false);
  const [success, setSuccess] = useState(false);
  const [error, setError] = useState("");

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const cleanEmail = email.trim();
    if (!cleanEmail) return;

    setLoading(true);
    setError("");
    setSuccess(false);

    try {
      const res = await fetch(`${apiUrl}/auth/forgot-password`, {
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
        setSuccess(true);
      } else if (res.status === 404) {
        setError(
          errorText ||
            `No registered account found with email "${cleanEmail}". Please contact the Business Head at bh1@example.com.`
        );
      } else {
        setError(
          errorText || "Failed to send password reset link. Please check your email and try again."
        );
      }
    } catch {
      setError("Network error occurred. Please check your internet connection and try again.");
    } finally {
      setLoading(false);
    }
  };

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

        <Card className="shadow-lg border-border">
          <CardHeader>
            <div className="flex items-center space-x-2 text-slate-700 dark:text-slate-300 mb-1">
              <KeyRound className="h-5 w-5 text-sky-600 dark:text-sky-400" />
              <span className="text-xs font-semibold uppercase tracking-wider">
                Account Recovery
              </span>
            </div>
            <CardTitle className="text-xl font-bold">Forgot Password</CardTitle>
            <CardDescription>
              Enter your registered email address to receive a secure password reset link.
            </CardDescription>
          </CardHeader>

          {success ? (
            <div className="p-6 pt-0 space-y-4">
              <div className="p-4 bg-emerald-50 dark:bg-emerald-950/40 border border-emerald-200 dark:border-emerald-900 rounded-lg text-emerald-800 dark:text-emerald-200 text-sm space-y-2">
                <div className="flex items-center space-x-2 font-semibold">
                  <CheckCircle2 className="h-5 w-5 text-emerald-600 dark:text-emerald-400 shrink-0" />
                  <span>Reset Link Sent!</span>
                </div>
                <p className="text-xs text-emerald-700 dark:text-emerald-300">
                  A password reset link has been sent to <strong>{email}</strong>. Please check your inbox and click the link to choose a new password.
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
            <form onSubmit={handleSubmit}>
              <CardContent className="space-y-4">
                {error && (
                  error.toLowerCase().includes("set password") ? (
                    <div className="p-4 bg-amber-50 dark:bg-amber-950/40 border border-amber-300 dark:border-amber-800 rounded-lg text-amber-950 dark:text-amber-200 text-xs space-y-2.5">
                      <div className="flex items-center space-x-2 font-semibold text-sm text-amber-900 dark:text-amber-100">
                        <Sparkles className="h-4 w-4 text-amber-600 dark:text-amber-400 shrink-0" />
                        <span>Initial Password Setup Required</span>
                      </div>
                      <p className="leading-relaxed">
                        {error}
                      </p>
                      <div className="pt-1">
                        <a
                          href="#/set-password"
                          className="inline-flex items-center justify-center w-full px-3 py-2 text-xs font-semibold rounded bg-amber-600 hover:bg-amber-700 text-white shadow-sm transition-colors"
                        >
                          <Sparkles className="mr-1.5 h-3.5 w-3.5" /> Go to Set Password Page
                        </a>
                      </div>
                    </div>
                  ) : (
                    <div className="p-3 text-xs bg-red-50 dark:bg-red-950/40 border border-red-200 dark:border-red-900 text-red-700 dark:text-red-300 rounded space-y-1.5">
                      <div className="flex items-start space-x-2">
                        <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" />
                        <div className="leading-relaxed">{error}</div>
                      </div>
                      {error.includes("bh1@example.com") && (
                        <div className="pl-6 pt-1">
                          <a
                            href={`mailto:bh1@example.com?subject=Account%20Access%20Request%20-%20AuditOps&body=Hi%20Shravan,%0D%0A%0D%0AI%20am%20trying%20to%20reset%20my%20password%20for%20AuditOps%20with%20email%20${encodeURIComponent(
                              email
                            )},%20but%20my%20account%20was%20not%20found.%20Could%20you%20please%20help%20set%20up%20my%20account?%0D%0A%0D%0AThank%20you.`}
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
                  <Label htmlFor="forgot-email">Registered Email</Label>
                  <Input
                    id="forgot-email"
                    type="email"
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    placeholder="your.email@adjectus.com"
                    required
                    autoFocus
                  />
                </div>
              </CardContent>

              <CardFooter className="flex flex-col space-y-3">
                <Button
                  type="submit"
                  className="w-full cursor-pointer"
                  disabled={loading || !email.trim()}
                >
                  {loading ? (
                    <>
                      <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                      Sending reset link...
                    </>
                  ) : (
                    <>
                      <Mail className="mr-2 h-4 w-4" />
                      Send Password Reset Link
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
                    href="#/set-password"
                    className="text-sky-600 dark:text-sky-400 font-medium hover:underline inline-flex items-center gap-1"
                  >
                    <Sparkles className="h-3.5 w-3.5" /> First time user? Set password
                  </a>
                </div>
              </CardFooter>
            </form>
          )}
        </Card>
      </div>
    </div>
  );
};
