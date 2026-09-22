import { useState } from "react";
import { Form, required, useLogin, useNotify } from "ra-core";
import type { SubmitHandler, FieldValues } from "react-hook-form";
import { Button } from "@/components/ui/button";
import { TextInput } from "@/components/admin/text-input";
import { Notification } from "@/components/admin/notification";
import {
  Briefcase,
  ClipboardCheck,
  ShieldAlert,
  Users,
} from "lucide-react";
import { PwaInstallButton } from "@/components/pwa/install-button";

/**
 * Login page displayed when authentication is enabled and the user is not authenticated.
 *
 * Supports Project Manager, Auditor (Internal Employee & Vendor Variable), and Admin logins.
 */
export const LoginPage = (props: { redirectTo?: string }) => {
  const { redirectTo = "/" } = props;
  const [loading, setLoading] = useState(false);
  const [defaultCredentials, setDefaultCredentials] = useState<{
    email: string;
    password: string;
  }>({
    email: "pm@adjectus.com",
    password: "password",
  });
  const [formKey, setFormKey] = useState(0);

  const login = useLogin();
  const notify = useNotify();

  const handleLogin = (values: FieldValues) => {
    setLoading(true);
    login(values, redirectTo)
      .then(() => {
        setLoading(false);
      })
      .catch((error) => {
        setLoading(false);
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

  const selectRole = (email: string, autoSubmit = false) => {
    setDefaultCredentials({ email, password: "password" });
    setFormKey((prev) => prev + 1);
    if (autoSubmit) {
      handleLogin({ email, password: "password" });
    }
  };

  return (
    <div className="min-h-screen flex">
      <div className="container relative grid flex-col items-center justify-center sm:max-w-none lg:grid-cols-2 lg:px-0">
        <div className="relative hidden h-full flex-col bg-muted p-10 text-white dark:border-r lg:flex">
          <div className="absolute inset-0 bg-zinc-900" />
          <div className="relative z-20 flex items-center text-lg font-medium">
            <img
              src="/official-website-logo.jpg"
              alt="Adjectus Services"
              className="mr-2 h-6 w-6 rounded object-contain"
            />
            Adjectus Services
          </div>

          <div className="relative z-20 my-auto space-y-6 max-w-md">
            <blockquote className="space-y-2">
              <h2 className="text-2xl font-bold tracking-tight">
                Audit Operations Management
              </h2>
              <p className="text-sm text-zinc-400">
                A unified platform connecting Project Managers, Field Auditors
                (Internal Employees & Vendor Partners), and System Administrators.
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
                  Dedicated login for field auditors to view assigned stores, verify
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
            <div className="flex flex-col space-y-2 text-center">
              <h1 className="text-2xl font-semibold tracking-tight">Sign in</h1>
              <p className="text-sm text-muted-foreground">
                Select a demo role or enter your credentials
              </p>
            </div>

            {/* Quick-select role buttons */}
            <div className="space-y-2">
              <span className="text-xs font-medium text-muted-foreground block">
                Quick Demo Logins:
              </span>
              <div className="grid grid-cols-2 gap-2">
                <Button
                  type="button"
                  variant={
                    defaultCredentials.email === "pm@adjectus.com"
                      ? "default"
                      : "outline"
                  }
                  size="sm"
                  className="h-auto py-2 flex flex-col items-start text-left cursor-pointer"
                  onClick={() => selectRole("pm@adjectus.com")}
                >
                  <div className="flex items-center gap-1.5 w-full">
                    <Briefcase className="h-3.5 w-3.5" />
                    <span className="font-semibold text-xs">Project Mgr</span>
                  </div>
                  <span className="text-[10px] opacity-80 truncate w-full">
                    pm@adjectus.com
                  </span>
                </Button>

                <Button
                  type="button"
                  variant={
                    defaultCredentials.email === "auditor.emp@adjectus.com"
                      ? "default"
                      : "outline"
                  }
                  size="sm"
                  className="h-auto py-2 flex flex-col items-start text-left cursor-pointer"
                  onClick={() => selectRole("auditor.emp@adjectus.com")}
                >
                  <div className="flex items-center gap-1.5 w-full">
                    <ClipboardCheck className="h-3.5 w-3.5 text-blue-500" />
                    <span className="font-semibold text-xs">Auditor (Emp)</span>
                  </div>
                  <span className="text-[10px] opacity-80 truncate w-full">
                    Internal Staff
                  </span>
                </Button>

                <Button
                  type="button"
                  variant={
                    defaultCredentials.email === "auditor.var@adjectus.com"
                      ? "default"
                      : "outline"
                  }
                  size="sm"
                  className="h-auto py-2 flex flex-col items-start text-left cursor-pointer"
                  onClick={() => selectRole("auditor.var@adjectus.com")}
                >
                  <div className="flex items-center gap-1.5 w-full">
                    <Users className="h-3.5 w-3.5 text-emerald-500" />
                    <span className="font-semibold text-xs">Auditor (Var)</span>
                  </div>
                  <span className="text-[10px] opacity-80 truncate w-full">
                    Vendor Partner
                  </span>
                </Button>

                <Button
                  type="button"
                  variant={
                    defaultCredentials.email === "admin@adjectus.com"
                      ? "default"
                      : "outline"
                  }
                  size="sm"
                  className="h-auto py-2 flex flex-col items-start text-left cursor-pointer"
                  onClick={() => selectRole("admin@adjectus.com")}
                >
                  <div className="flex items-center gap-1.5 w-full">
                    <ShieldAlert className="h-3.5 w-3.5" />
                    <span className="font-semibold text-xs">Admin</span>
                  </div>
                  <span className="text-[10px] opacity-80 truncate w-full">
                    admin@adjectus.com
                  </span>
                </Button>
              </div>
            </div>

            <Form
              key={formKey}
              defaultValues={defaultCredentials}
              className="space-y-4"
              onSubmit={handleSubmit}
            >
              <TextInput
                label="Email"
                source="email"
                type="email"
                validate={required()}
              />
              <TextInput
                label="Password"
                source="password"
                type="password"
                validate={required()}
              />
              <Button
                type="submit"
                className="w-full cursor-pointer"
                disabled={loading}
              >
                {loading ? "Signing in..." : "Sign in"}
              </Button>
            </Form>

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
