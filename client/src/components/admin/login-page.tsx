import { useState } from "react";
import { Form, required, useLogin, useNotify } from "ra-core";
import type { SubmitHandler, FieldValues } from "react-hook-form";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { TextInput } from "@/components/admin/text-input";
import { Notification } from "@/components/admin/notification";
import {
  Briefcase,
  ClipboardCheck,
  ShieldAlert,
  Mail,
  Loader2,
  CheckCircle2,
  AlertCircle,
  ArrowLeft,
  Copy,
  KeyRound,
} from "lucide-react";
import { PwaInstallButton } from "@/components/pwa/install-button";
import { apiUrl } from "@/app/dataProvider";

/**
 * Login page displayed when authentication is enabled and the user is not authenticated.
 *
 * Supports Project Manager, Auditor (Internal Employee), and Admin logins.
 * Includes "Password not set" on-login detection and "Forgot password" flow.
 */
export const LoginPage = (props: { redirectTo?: string }) => {
  const { redirectTo = "/" } = props;
  const [loading, setLoading] = useState(false);
  const [viewMode, setViewMode] = useState<"login" | "forgot_password">("login");

  // State when a user tries to login but hasn't set up a password yet
  const [passwordNotSetInfo, setPasswordNotSetInfo] = useState<{
    active: boolean;
    email: string;
    sending: boolean;
    sent: boolean;
    error: string;
  }>({
    active: false,
    email: "",
    sending: false,
    sent: false,
    error: "",
  });

  // State for forgot password flow
  const [forgotEmail, setForgotEmail] = useState("");
  const [forgotLoading, setForgotLoading] = useState(false);
  const [forgotSuccess, setForgotSuccess] = useState(false);
  const [forgotError, setForgotError] = useState("");

  const login = useLogin();
  const notify = useNotify();

  const handleSendSetupEmail = async (emailToSend: string) => {
    if (!emailToSend.trim()) return;
    setPasswordNotSetInfo((prev) => ({ ...prev, sending: true, error: "" }));

    try {
      const res = await fetch(`${apiUrl}/auth/invite`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ email: emailToSend.trim() }),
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
        setPasswordNotSetInfo((prev) => ({
          ...prev,
          sending: false,
          sent: true,
          error: "",
        }));
      } else {
        setPasswordNotSetInfo((prev) => ({
          ...prev,
          sending: false,
          error: errorText || "Failed to send password setup email.",
        }));
      }
    } catch {
      setPasswordNotSetInfo((prev) => ({
        ...prev,
        sending: false,
        error: "Network error occurred. Please try again.",
      }));
    }
  };

  const handleForgotPasswordSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!forgotEmail.trim()) return;

    setForgotLoading(true);
    setForgotError("");
    setForgotSuccess(false);

    try {
      const res = await fetch(`${apiUrl}/auth/forgot-password`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ email: forgotEmail.trim() }),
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
        setForgotSuccess(true);
      } else if (res.status === 404) {
        setForgotError(
          errorText ||
            `No registered account found with email "${forgotEmail}". Please contact the Business Head at bh1@example.com.`
        );
      } else {
        setForgotError(
          errorText || "Failed to send password reset link. Please check your email."
        );
      }
    } catch {
      setForgotError("Network error occurred. Please check your connection and try again.");
    } finally {
      setForgotLoading(false);
    }
  };

  const handleLogin = (values: FieldValues) => {
    setLoading(true);
    setPasswordNotSetInfo({
      active: false,
      email: "",
      sending: false,
      sent: false,
      error: "",
    });

    login(values, redirectTo)
      .then(() => {
        setLoading(false);
      })
      .catch((error) => {
        setLoading(false);

        const errorBody = error?.body as Record<string, unknown> | undefined;
        const isPasswordNotSet =
          errorBody?.passwordNotSet === true ||
          (typeof error?.message === "string" &&
            error.message.toLowerCase().includes("not set up your password"));

        if (isPasswordNotSet) {
          const userEmail =
            (typeof errorBody?.email === "string" ? errorBody.email : "") ||
            (typeof values?.email === "string" ? values.email : "");

          setPasswordNotSetInfo({
            active: true,
            email: userEmail,
            sending: false,
            sent: false,
            error: "",
          });
          return;
        }

        notify(
          typeof error === "string"
            ? error
            : typeof error === "undefined" || !error.message
              ? "ra.auth.sign_in_error"
              : error.message,
          {
            type: "error",
            messageArgs: {
              _:
                typeof error === "string"
                  ? error
                  : error && error.message
                    ? error.message
                    : undefined,
            },
          },
        );
      });
  };

  const handleSubmit: SubmitHandler<FieldValues> = (values) => {
    handleLogin(values);
  };

  return (
    <div className="min-h-screen flex">
      <div className="container relative grid flex-col items-center justify-center sm:max-w-none lg:grid-cols-2 lg:px-0">
        <div className="relative hidden h-full flex-col bg-muted p-10 text-white dark:border-r lg:flex">
          <div className="absolute inset-0 bg-zinc-900" />
          <div className="relative z-20 flex items-center text-lg font-medium">
            <img
              src={`${import.meta.env.BASE_URL}official-website-logo.jpg`}
              alt="Adjectus Services"
              className="mr-2 h-6 w-6 rounded object-contain"
            />
            Adjectus Services
          </div>

          <div className="relative z-20 my-auto space-y-6 max-w-md">
            <blockquote className="space-y-2">
              <h2 className="text-2xl font-bold tracking-tight">
                AuditOps
              </h2>
              <p className="text-sm text-zinc-400">
                Audit Operations Management Platform
              </p>
            </blockquote>

            <div className="space-y-3 pt-4 border-t border-zinc-800 text-xs text-zinc-300">
              <div className="flex items-start gap-3">
                <Briefcase className="h-4 w-4 text-sky-400 shrink-0 mt-0.5" />
                <div>
                  <span className="font-semibold text-white">
                    Project Manager Portal:
                  </span>{" "}
                  Create proforma invoices, schedule audits, assign auditors, and
                  track execution.
                </div>
              </div>

              <div className="flex items-start gap-3">
                <ClipboardCheck className="h-4 w-4 text-emerald-400 shrink-0 mt-0.5" />
                <div>
                  <span className="font-semibold text-white">Auditor Portal:</span>{" "}
                  Dedicated login for internal staff auditors to view assigned stores, verify
                  physical stock counts, and report completions directly to PMs.
                </div>
              </div>

              <div className="flex items-start gap-3">
                <ShieldAlert className="h-4 w-4 text-amber-400 shrink-0 mt-0.5" />
                <div>
                  <span className="font-semibold text-white">Admin Portal:</span>{" "}
                  Manage master data: cities, clients, brands, internal staff, and
                  vendors.
                </div>
              </div>
            </div>
          </div>

          <div className="relative z-20 mt-auto text-xs text-zinc-500">
            Adjectus Services Pvt Ltd &copy; 2026. All rights reserved.
          </div>
        </div>

        <div className="lg:p-8 flex items-center justify-center">
          <div className="mx-auto flex w-full flex-col justify-center space-y-6 sm:w-[380px]">
            {viewMode === "login" ? (
              <>
                <div className="flex flex-col space-y-2 text-center">
                  <h1 className="text-2xl font-semibold tracking-tight">Sign in</h1>
                  <p className="text-sm text-muted-foreground">
                    Enter your credentials to access your account
                  </p>
                </div>

                {/* Password Not Set Banner: Shown ONLY when user attempts to login without having set up a password */}
                {passwordNotSetInfo.active && (
                  <div className="p-4 rounded-lg bg-amber-50 dark:bg-amber-950/40 border border-amber-200 dark:border-amber-900 text-amber-900 dark:text-amber-200 text-xs space-y-3">
                    <div className="flex items-start gap-2.5">
                      <AlertCircle className="h-5 w-5 text-amber-600 dark:text-amber-400 shrink-0 mt-0.5" />
                      <div className="space-y-1">
                        <p className="font-semibold text-sm">
                          You haven't set up your password yet.
                        </p>
                        <p className="text-muted-foreground">
                          Your account exists for{" "}
                          <strong>{passwordNotSetInfo.email}</strong>, but no
                          password has been established. Click below to receive a
                          password setup link, or go to the{" "}
                          <a
                            href="#/set-password"
                            className="font-medium underline text-amber-950 dark:text-amber-100"
                          >
                            Set Password
                          </a>{" "}
                          page.
                        </p>
                      </div>
                    </div>

                    {passwordNotSetInfo.error && (
                      <p className="text-red-600 dark:text-red-400 font-medium">
                        {passwordNotSetInfo.error}
                      </p>
                    )}

                    {passwordNotSetInfo.sent ? (
                      <div className="flex items-center gap-2 p-2.5 bg-emerald-50 dark:bg-emerald-950/40 border border-emerald-200 dark:border-emerald-900 rounded text-emerald-800 dark:text-emerald-200 font-medium">
                        <CheckCircle2 className="h-4 w-4 text-emerald-600 shrink-0" />
                        <span>
                          Password setup email sent to{" "}
                          <strong>{passwordNotSetInfo.email}</strong>! Please
                          check your inbox.
                        </span>
                      </div>
                    ) : (
                      <Button
                        type="button"
                        size="sm"
                        className="w-full cursor-pointer bg-amber-600 hover:bg-amber-700 text-white"
                        disabled={passwordNotSetInfo.sending}
                        onClick={() =>
                          handleSendSetupEmail(passwordNotSetInfo.email)
                        }
                      >
                        {passwordNotSetInfo.sending ? (
                          <>
                            <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                            Sending setup link...
                          </>
                        ) : (
                          <>
                            <Mail className="mr-2 h-4 w-4" />
                            Send Password Setup Link to Email
                          </>
                        )}
                      </Button>
                    )}
                  </div>
                )}

                <Form
                  defaultValues={{ email: "", password: "" }}
                  className="space-y-4"
                  onSubmit={handleSubmit}
                >
                  <TextInput
                    label="Email"
                    source="email"
                    type="email"
                    validate={required()}
                  />
                  <div>
                    <TextInput
                      label="Password"
                      source="password"
                      type="password"
                      validate={required()}
                    />
                    <div className="flex justify-end pt-1">
                      <a
                        href="#/forgot-password"
                        className="text-xs text-sky-600 dark:text-sky-400 hover:underline cursor-pointer"
                      >
                        Forgot password?
                      </a>
                    </div>
                  </div>

                  <Button
                    type="submit"
                    className="w-full cursor-pointer"
                    disabled={loading}
                  >
                    {loading ? "Signing in..." : "Sign in"}
                  </Button>

                  <div className="pt-3 border-t border-border/60 text-center text-xs text-muted-foreground flex items-center justify-center gap-1.5">
                    <span>First time logging in?</span>
                    <a
                      href="#/set-password"
                      className="font-medium text-emerald-600 dark:text-emerald-400 hover:underline"
                    >
                      Set up your password
                    </a>
                  </div>
                </Form>

                <div className="rounded-lg border border-border/80 bg-muted/40 p-3 text-xs space-y-2">
                  <div className="flex items-center gap-1.5 font-semibold text-foreground">
                    <KeyRound className="h-3.5 w-3.5 text-primary" />
                    <span>Demo Credentials</span>
                  </div>
                  <div className="space-y-1.5">
                    {[
                      {
                        role: "Business Head",
                        email: "sloka.reddy@adjectus.com",
                        password: "Sloka@12345",
                      },
                      {
                        role: "Project Manager",
                        email: "giriraaj.sinha@adjectus.com",
                        password: "Giriraaj@12345",
                      },
                      {
                        role: "Internal Auditor",
                        email: "ujjwal.nayar@adjectus.com",
                        password: "Ujjwal@12345",
                      },
                    ].map((cred) => (
                      <div
                        key={cred.role}
                        className="flex items-center justify-between gap-2 rounded bg-background/80 px-2.5 py-2 border border-border/50"
                      >
                        <div className="min-w-0 space-y-0.5">
                          <div className="font-semibold text-primary text-[11px]">
                            {cred.role}
                          </div>
                          <div className="font-mono text-[11px] text-foreground break-all">
                            {cred.email}{" "}
                            <span className="text-muted-foreground">/</span>{" "}
                            {cred.password}
                          </div>
                        </div>
                        <button
                          type="button"
                          title={`Copy ${cred.role} credentials`}
                          onClick={() => {
                            navigator.clipboard?.writeText(
                              `${cred.email}\n${cred.password}`,
                            );
                            notify(`Copied ${cred.role} email & password`, {
                              type: "info",
                            });
                          }}
                          className="shrink-0 p-1 rounded text-muted-foreground hover:text-foreground hover:bg-muted cursor-pointer"
                        >
                          <Copy className="h-3.5 w-3.5" />
                        </button>
                      </div>
                    ))}
                  </div>
                </div>
              </>
            ) : (
              <>
                <div className="flex flex-col space-y-2 text-center">
                  <h1 className="text-2xl font-semibold tracking-tight">
                    Forgot password
                  </h1>
                  <p className="text-sm text-muted-foreground">
                    Enter your registered email address to receive a password reset link
                  </p>
                </div>

                {forgotSuccess ? (
                  <div className="space-y-4 pt-2">
                    <div className="p-4 bg-emerald-50 dark:bg-emerald-950/40 border border-emerald-200 dark:border-emerald-900 rounded-lg text-emerald-800 dark:text-emerald-200 text-sm space-y-2">
                      <div className="flex items-center space-x-2 font-semibold">
                        <CheckCircle2 className="h-5 w-5 text-emerald-600 dark:text-emerald-400 shrink-0" />
                        <span>Reset link sent!</span>
                      </div>
                      <p className="text-xs text-emerald-700 dark:text-emerald-300">
                        If an account exists for <strong>{forgotEmail}</strong>, we have
                        sent a password reset link. Please check your inbox and click the
                        link to choose a new password.
                      </p>
                    </div>
                    <Button
                      type="button"
                      className="w-full cursor-pointer"
                      onClick={() => {
                        setViewMode("login");
                        setForgotSuccess(false);
                      }}
                    >
                      <ArrowLeft className="mr-2 h-4 w-4" /> Back to Sign in
                    </Button>
                  </div>
                ) : (
                  <form onSubmit={handleForgotPasswordSubmit} className="space-y-4">
                    {forgotError && (
                      <div className="p-3 text-xs bg-red-50 dark:bg-red-950/40 border border-red-200 dark:border-red-900 text-red-700 dark:text-red-300 rounded space-y-1.5">
                        <div className="flex items-start space-x-2">
                          <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" />
                          <div className="leading-relaxed">
                            {forgotError}
                          </div>
                        </div>
                        {forgotError.includes("bh1@example.com") && (
                          <div className="pl-6 pt-1">
                            <a
                              href={`mailto:bh1@example.com?subject=Account%20Access%20Request%20-%20AuditOps&body=Hi%20Shravan,%0D%0A%0D%0AI%20am%20trying%20to%20reset%20my%20password%20for%20AuditOps%20with%20email%20${encodeURIComponent(
                                forgotEmail
                              )},%20but%20my%20account%20was%20not%20found.%20Could%20you%20please%20help%20set%20up%20my%20account?%0D%0A%0D%0AThank%20you.`}
                              className="font-medium underline hover:text-red-900 dark:hover:text-red-200 inline-flex items-center gap-1"
                            >
                              <Mail className="h-3 w-3" /> Email Business Head (bh1@example.com)
                            </a>
                          </div>
                        )}
                      </div>
                    )}
                    <div className="space-y-1.5">
                      <Label htmlFor="forgotEmail">Registered Email</Label>
                      <Input
                        id="forgotEmail"
                        type="email"
                        value={forgotEmail}
                        onChange={(e) => setForgotEmail(e.target.value)}
                        placeholder="your.email@adjectus.com"
                        required
                        autoFocus
                      />
                    </div>
                    <Button
                      type="submit"
                      className="w-full cursor-pointer"
                      disabled={forgotLoading || !forgotEmail.trim()}
                    >
                      {forgotLoading ? (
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
                    <Button
                      type="button"
                      variant="ghost"
                      className="w-full text-xs text-muted-foreground hover:text-foreground cursor-pointer"
                      onClick={() => {
                        setViewMode("login");
                        setForgotError("");
                      }}
                    >
                      <ArrowLeft className="mr-2 h-3.5 w-3.5" /> Back to Sign in
                    </Button>
                  </form>
                )}
              </>
            )}

            <div className="relative pt-2">
              <div className="absolute inset-0 flex items-center">
                <span className="w-full border-t border-border" />
              </div>
              <div className="relative flex justify-center text-[10px] uppercase tracking-wider">
                <span className="bg-background px-2 text-muted-foreground font-medium">
                  Mobile & Desktop App
                </span>
              </div>
            </div>

            <PwaInstallButton />
          </div>
        </div>
      </div>
      <Notification />
    </div>
  );
};
