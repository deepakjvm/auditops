import { AuthProvider, HttpError } from "ra-core";
import { apiUrl } from "./dataProvider";

export const authProvider: AuthProvider = {
  login: async ({ email, username, password }) => {
    const userEmail = email || username;
    const response = await fetch(`${apiUrl}/auth/login`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email: userEmail, password }),
    });

    if (!response.ok) {
      let message = "Invalid email or password";
      let errorData: Record<string, unknown> = {};
      try {
        errorData = await response.json();
        if (typeof errorData.message === "string") {
          message = errorData.message;
        }
      } catch {
        // use default message
      }
      return Promise.reject(new HttpError(message, response.status, { message, ...errorData }));
    }

    const auth = await response.json();
    localStorage.setItem("token", auth.token);
    localStorage.setItem(
      "user",
      JSON.stringify({
        id: auth.id,
        fullName: auth.name,
        email: auth.email,
        avatar: auth.avatar,
        role: auth.role,
        auditorType: auth.auditorType,
        vendorId: auth.vendorId,
        vendorName: auth.vendorName,
        phoneNum: auth.phoneNum,
        isOyo: auth.isOyo,
      }),
    );
    return Promise.resolve({ redirectTo: "/" });
  },

  logout: () => {
    localStorage.removeItem("token");
    localStorage.removeItem("user");
    return Promise.resolve("/login");
  },

  checkError: (error) => {
    const status = error?.status;
    if (status === 401) {
      localStorage.removeItem("token");
      localStorage.removeItem("user");
      return Promise.reject();
    }
    return Promise.resolve();
  },

  checkAuth: () => {
    return localStorage.getItem("token") ? Promise.resolve() : Promise.reject();
  },

  getPermissions: () => {
    const persistedUser = localStorage.getItem("user");
    if (!persistedUser) return Promise.resolve(undefined);
    try {
      const user = JSON.parse(persistedUser);
      return Promise.resolve(user.role);
    } catch {
      return Promise.resolve(undefined);
    }
  },

  getIdentity: () => {
    const persistedUser = localStorage.getItem("user");
    if (!persistedUser) {
      return Promise.reject();
    }
    try {
      const user = JSON.parse(persistedUser);
      return Promise.resolve({
        id: user.id,
        fullName: user.fullName || user.email,
        avatar: user.avatar,
        email: user.email,
        role: user.role,
        auditorType: user.auditorType,
        vendorName: user.vendorName,
        phoneNum: user.phoneNum,
        isOyo: user.isOyo,
      });
    } catch {
      return Promise.reject();
    }
  },

  canAccess: async ({ resource, action }) => {
    const persistedUser = localStorage.getItem("user");
    if (!persistedUser) return false;
    try {
      const user = JSON.parse(persistedUser);
      const role = user.role;
      if (role === "ROLE_BUSINESS_HEAD") {
        return true;
      }
      if (role === "ROLE_AUDITOR") {
        if (!resource || resource === "dashboard") {
          return true;
        }
        if (
          resource === "auditor/running" ||
          resource === "auditor/upcoming" ||
          resource === "auditor/billing" ||
          resource === "auditor/in-review-billing" ||
          resource === "auditor/completed-billing" ||
          resource === "auditor/completed" ||
          resource?.startsWith("auditor") ||
          resource === "my-audits" ||
          resource === "audits"
        ) {
          return true;
        }
        if (
          resource === "cities" ||
          resource === "clients" ||
          resource === "brands"
        ) {
          return (
            action === "read" ||
            action === "show" ||
            !action
          );
        }
        return false;
      }
      if (role === "ROLE_PROJECT_MANAGER") {
        if (resource === "project-managers") {
          return false;
        }
        if (resource === "internal-auditors" || resource === "cities") {
          return (
            action === "read" ||
            action === "show" ||
            action === "list" ||
            !action
          );
        }
        if (resource === "clients" || resource === "brands") {
          return true;
        }
        return true;
      }
      return false;
    } catch {
      return false;
    }
  },
};
