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
      try {
        const errorData = await response.json();
        if (errorData.message) {
          message = errorData.message;
        }
      } catch {
        // use default message
      }
      return Promise.reject(new HttpError(message, response.status, { message }));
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
      if (role === "ROLE_ADMIN") {
        return (
          resource === "dashboard" ||
          resource === "project-managers" ||
          resource === "employees" ||
          resource === "freelancers" ||
          resource === "vendors" ||
          resource === "variables" ||
          resource === "cities" ||
          resource === "clients" ||
          resource === "brands" ||
          resource === "proformas" ||
          resource === "audits" ||
          resource === "pending" ||
          resource === "scheduled" ||
          resource === "assigned" ||
          resource === "completed" ||
          resource === "cancelled" ||
          resource === "billing" ||
          resource === "pm-billing"
        );
      }
      if (role === "ROLE_AUDITOR") {
        if (
          resource === "auditor/due" ||
          resource === "auditor/upcoming" ||
          resource === "auditor/billing" ||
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
            action === "list" ||
            action === "show" ||
            action === "export" ||
            !action
          );
        }
        return false;
      }
      if (role === "ROLE_PROJECT_MANAGER") {
        if (resource === "employees") {
          return false;
        }
        if (
          resource === "vendors" ||
          resource === "variables" ||
          resource === "cities" ||
          resource === "clients" ||
          resource === "brands"
        ) {
          return (
            action === "read" ||
            action === "list" ||
            action === "show" ||
            action === "export" ||
            !action
          );
        }
        return true;
      }
      return false;
    } catch {
      return false;
    }
  },
};
