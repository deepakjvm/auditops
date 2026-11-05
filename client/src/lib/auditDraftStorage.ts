/**
 * IndexedDB storage for persisting audit execution modal drafts
 * (variance report, sign-off copy, notes) across modal close/reopen and page navigation.
 */

const DB_NAME = "auditops_drafts_db";
const STORE_NAME = "audit_execution_drafts";
const DB_VERSION = 1;

export interface AuditDraftData {
  auditId: string;
  varianceReportFile?: File | null;
  signOffFile?: File | null;
  notes?: string;
  savedAt: number;
}

function openDraftDB(): Promise<IDBDatabase> {
  return new Promise((resolve, reject) => {
    if (typeof window === "undefined" || !("indexedDB" in window)) {
      return reject(new Error("IndexedDB is not supported in this environment"));
    }
    const request = window.indexedDB.open(DB_NAME, DB_VERSION);
    request.onupgradeneeded = () => {
      const db = request.result;
      if (!db.objectStoreNames.contains(STORE_NAME)) {
        db.createObjectStore(STORE_NAME, { keyPath: "auditId" });
      }
    };
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error);
  });
}

export async function saveExecutionDraft(
  auditId: number | string,
  data: {
    varianceReportFile?: File | null;
    signOffFile?: File | null;
    notes?: string;
  }
): Promise<void> {
  try {
    const db = await openDraftDB();
    const entry: AuditDraftData = {
      auditId: String(auditId),
      varianceReportFile: data.varianceReportFile || null,
      signOffFile: data.signOffFile || null,
      notes: data.notes || "",
      savedAt: Date.now(),
    };

    return new Promise((resolve, reject) => {
      const tx = db.transaction(STORE_NAME, "readwrite");
      const store = tx.objectStore(STORE_NAME);
      const req = store.put(entry);
      req.onsuccess = () => resolve();
      req.onerror = () => reject(req.error);
    });
  } catch (err) {
    console.warn("Could not save execution draft to IndexedDB:", err);
  }
}

export async function loadExecutionDraft(
  auditId: number | string
): Promise<AuditDraftData | null> {
  try {
    const db = await openDraftDB();
    return new Promise((resolve, reject) => {
      const tx = db.transaction(STORE_NAME, "readonly");
      const store = tx.objectStore(STORE_NAME);
      const req = store.get(String(auditId));
      req.onsuccess = () => {
        const result = req.result as AuditDraftData | undefined;
        if (!result) {
          resolve(null);
          return;
        }

        // Rehydrate File objects if they were deserialized as raw Blobs in certain browser versions
        if (result.varianceReportFile && !(result.varianceReportFile instanceof File)) {
          const blob = result.varianceReportFile as any;
          result.varianceReportFile = new File([blob], blob.name || "variance-report.xlsx", {
            type: blob.type || "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
          });
        }
        if (result.signOffFile && !(result.signOffFile instanceof File)) {
          const blob = result.signOffFile as any;
          result.signOffFile = new File([blob], blob.name || "sign-off-copy", {
            type: blob.type || "application/octet-stream",
          });
        }

        resolve(result);
      };
      req.onerror = () => reject(req.error);
    });
  } catch (err) {
    console.warn("Could not load execution draft from IndexedDB:", err);
    return null;
  }
}

export async function clearExecutionDraft(auditId: number | string): Promise<void> {
  try {
    const db = await openDraftDB();
    return new Promise((resolve, reject) => {
      const tx = db.transaction(STORE_NAME, "readwrite");
      const store = tx.objectStore(STORE_NAME);
      const req = store.delete(String(auditId));
      req.onsuccess = () => resolve();
      req.onerror = () => reject(req.error);
    });
  } catch (err) {
    console.warn("Could not clear execution draft from IndexedDB:", err);
  }
}
