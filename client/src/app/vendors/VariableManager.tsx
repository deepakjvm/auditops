import { useState } from "react";
import { useDataProvider, useNotify, useGetList } from "ra-core";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import {
  Tooltip,
  TooltipContent,
  TooltipTrigger,
} from "@/components/ui/tooltip";
import { Badge } from "@/components/ui/badge";
import { Plus, Trash2, Edit2, Check, X, Users, Ban } from "lucide-react";

interface VariableItem {
  id: number;
  name: string;
  phoneNum: string;
  location?: string;
  email?: string;
  vendorId?: number;
  hasCompletedAudits?: boolean;
}

interface VariableManagerProps {
  vendorId: number | string;
  vendorName?: string;
  vendorPhone?: string;
}

export const VariableManager = ({
  vendorId,
  vendorName,
  vendorPhone,
}: VariableManagerProps) => {
  const dataProvider = useDataProvider();
  const notify = useNotify();

  const [newName, setNewName] = useState("");
  const [newPhone, setNewPhone] = useState("");
  const [newLocation, setNewLocation] = useState("");
  const [newEmail, setNewEmail] = useState("");
  const [isAdding, setIsAdding] = useState(false);

  const [editingId, setEditingId] = useState<number | null>(null);
  const [editName, setEditName] = useState("");
  const [editPhone, setEditPhone] = useState("");
  const [editLocation, setEditLocation] = useState("");
  const [editEmail, setEditEmail] = useState("");

  const numericVendorId = Number(vendorId);

  const { data: variables, isPending, refetch } = useGetList<VariableItem>(
    "variables",
    {
      filter: { vendorId: numericVendorId },
      pagination: { page: 1, perPage: 100 },
      sort: { field: "name", order: "ASC" },
    }
  );

  const handleAddVariable = async (e: React.FormEvent) => {
    e.preventDefault();
    const trimmedName = newName.trim();
    if (!trimmedName) return;

    const trimmedPhone = newPhone.trim();
    if (!trimmedPhone) {
      notify("Phone number is required", { type: "warning" });
      return;
    }

    if (!/^[0-9]{10}$/.test(trimmedPhone.replace(/\D/g, ""))) {
      notify("Phone number must be a 10-digit number", { type: "warning" });
      return;
    }

    setIsAdding(true);
    try {
      await dataProvider.create("variables", {
        data: {
          name: trimmedName,
          phoneNum: trimmedPhone,
          location: newLocation.trim() || null,
          email: newEmail.trim() || null,
          vendorId: numericVendorId,
        },
      });
      notify("Vendor agent added successfully", { type: "info" });
      setNewName("");
      setNewPhone("");
      setNewLocation("");
      setNewEmail("");
      refetch();
    } catch (err: unknown) {
      const msg =
        err instanceof Error ? err.message : "Failed to add vendor agent";
      notify(msg, { type: "warning" });
    } finally {
      setIsAdding(false);
    }
  };

  const startEdit = (v: VariableItem) => {
    setEditingId(v.id);
    setEditName(v.name);
    setEditPhone(v.phoneNum || "");
    setEditLocation(v.location || "");
    setEditEmail(v.email || "");
  };

  const cancelEdit = () => {
    setEditingId(null);
    setEditName("");
    setEditPhone("");
    setEditLocation("");
    setEditEmail("");
  };

  const handleSaveEdit = async (id: number) => {
    const trimmed = editName.trim();
    if (!trimmed) return;

    const trimmedPhone = editPhone.trim();
    if (trimmedPhone && !/^[0-9]{10}$/.test(trimmedPhone.replace(/\D/g, ""))) {
      notify("Phone number must be a 10-digit number", { type: "warning" });
      return;
    }

    try {
      await dataProvider.update("variables", {
        id,
        data: {
          name: trimmed,
          phoneNum: trimmedPhone,
          location: editLocation.trim() || null,
          email: editEmail.trim() || null,
          vendorId: numericVendorId,
        },
        previousData: { id },
      });
      notify("Vendor agent updated successfully", { type: "info" });
      cancelEdit();
      refetch();
    } catch (err: unknown) {
      const msg =
        err instanceof Error ? err.message : "Failed to update vendor agent";
      notify(msg, { type: "warning" });
    }
  };

  const handleDeleteVariable = async (v: VariableItem) => {
    if (v.hasCompletedAudits) {
      notify("Cannot delete vendor agent who has completed audits", {
        type: "warning",
      });
      return;
    }

    if (!window.confirm(`Are you sure you want to delete vendor agent "${v.name}"?`)) {
      return;
    }

    try {
      await dataProvider.delete("variables", {
        id: v.id,
        previousData: v,
      });
      notify("Vendor agent deleted", { type: "info" });
      refetch();
    } catch (err: unknown) {
      const msg =
        err instanceof Error ? err.message : "Failed to delete vendor agent";
      notify(msg, { type: "warning" });
    }
  };

  return (
    <Card className="w-full">
      <CardHeader>
        <div className="flex items-center gap-2">
          <Users className="w-5 h-5 text-primary" />
          <CardTitle className="text-lg">
            Vendor Agents {vendorName ? `for ${vendorName}` : ""}
          </CardTitle>
        </div>
        <CardDescription>
          Manage vendor agents associated with this vendor.
        </CardDescription>
      </CardHeader>
      <CardContent className="flex flex-col gap-6">
        {/* Add Variable Form */}
        <form onSubmit={handleAddVariable} className="p-3 bg-secondary/30 rounded-lg border space-y-3">
          <span className="text-xs font-semibold text-foreground block">
            Add New Vendor Agent
          </span>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-2">
            <Input
              placeholder="Agent Name *"
              value={newName}
              onChange={(e) => setNewName(e.target.value)}
              disabled={isAdding}
              required
              className="text-xs"
            />
            <Input
              placeholder="Phone Number *"
              value={newPhone}
              onChange={(e) => setNewPhone(e.target.value)}
              disabled={isAdding}
              required
              className="text-xs"
            />
            <Input
              placeholder="Location"
              value={newLocation}
              onChange={(e) => setNewLocation(e.target.value)}
              disabled={isAdding}
              className="text-xs"
            />
            <Input
              placeholder="Email"
              type="email"
              value={newEmail}
              onChange={(e) => setNewEmail(e.target.value)}
              disabled={isAdding}
              className="text-xs"
            />
          </div>
          <div className="flex justify-end">
            <Button
              type="submit"
              disabled={isAdding || !newName.trim() || !newPhone.trim()}
              size="sm"
              className="h-8 text-xs cursor-pointer"
            >
              <Plus className="w-3.5 h-3.5 mr-1" />
              Add Vendor Agent
            </Button>
          </div>
        </form>

        {/* Vendor Agents Table */}
        <div className="border rounded-md overflow-hidden">
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead className="w-14">ID</TableHead>
                <TableHead>Agent Name</TableHead>
                <TableHead>Phone No.</TableHead>
                <TableHead>Location</TableHead>
                <TableHead>Email</TableHead>
                <TableHead className="w-28">Audits</TableHead>
                <TableHead className="w-24 text-right">Actions</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {isPending ? (
                <TableRow>
                  <TableCell
                    colSpan={7}
                    className="text-center py-4 text-muted-foreground"
                  >
                    Loading vendor agents...
                  </TableCell>
                </TableRow>
              ) : !variables || variables.length === 0 ? (
                <TableRow>
                  <TableCell
                    colSpan={7}
                    className="text-center py-6 text-muted-foreground text-sm"
                  >
                    No vendor agents found for this vendor. Add one above.
                  </TableCell>
                </TableRow>
              ) : (
                variables.map((v) => (
                  <TableRow key={v.id}>
                    <TableCell className="text-muted-foreground font-mono text-xs">
                      #{v.id}
                    </TableCell>
                    <TableCell>
                      {editingId === v.id ? (
                        <Input
                          value={editName}
                          onChange={(e) => setEditName(e.target.value)}
                          className="h-7 text-xs"
                          autoFocus
                          onKeyDown={(e) => {
                            if (e.key === "Enter") {
                              e.preventDefault();
                              handleSaveEdit(v.id);
                            } else if (e.key === "Escape") {
                              cancelEdit();
                            }
                          }}
                        />
                      ) : (
                        <div className="flex items-center gap-1.5">
                          <span className="font-medium text-xs">{v.name}</span>
                          {((vendorName &&
                            v.name?.trim().toLowerCase() === vendorName.trim().toLowerCase()) ||
                            (vendorPhone &&
                              v.phoneNum?.replace(/\D/g, "") ===
                                vendorPhone.replace(/\D/g, ""))) && (
                            <Badge
                              variant="outline"
                              className="text-[10px] py-0 px-1 bg-primary/10 text-primary border-primary/30"
                            >
                              Vendor (Self)
                            </Badge>
                          )}
                        </div>
                      )}
                    </TableCell>
                    <TableCell>
                      {editingId === v.id ? (
                        <Input
                          value={editPhone}
                          onChange={(e) => setEditPhone(e.target.value)}
                          className="h-7 text-xs"
                          onKeyDown={(e) => {
                            if (e.key === "Enter") {
                              e.preventDefault();
                              handleSaveEdit(v.id);
                            } else if (e.key === "Escape") {
                              cancelEdit();
                            }
                          }}
                        />
                      ) : (
                        <span className="text-muted-foreground text-xs">
                          {v.phoneNum || "—"}
                        </span>
                      )}
                    </TableCell>
                    <TableCell>
                      {editingId === v.id ? (
                        <Input
                          value={editLocation}
                          onChange={(e) => setEditLocation(e.target.value)}
                          className="h-7 text-xs"
                          placeholder="Location"
                        />
                      ) : (
                        <span className="text-muted-foreground text-xs">
                          {v.location || "—"}
                        </span>
                      )}
                    </TableCell>
                    <TableCell>
                      {editingId === v.id ? (
                        <Input
                          value={editEmail}
                          onChange={(e) => setEditEmail(e.target.value)}
                          className="h-7 text-xs"
                          placeholder="Email"
                        />
                      ) : (
                        <span className="text-muted-foreground text-xs">
                          {v.email || "—"}
                        </span>
                      )}
                    </TableCell>
                    <TableCell>
                      {v.hasCompletedAudits ? (
                        <Badge variant="secondary" className="text-[10px] font-normal text-emerald-700 bg-emerald-50 dark:bg-emerald-950/40">
                          Has Completed
                        </Badge>
                      ) : (
                        <span className="text-[11px] text-muted-foreground italic">
                          None
                        </span>
                      )}
                    </TableCell>
                    <TableCell className="text-right">
                      {editingId === v.id ? (
                        <div className="flex items-center justify-end gap-1">
                          <Button
                            size="icon"
                            variant="ghost"
                            className="h-7 w-7 text-green-600 hover:text-green-700"
                            onClick={() => handleSaveEdit(v.id)}
                            title="Save"
                          >
                            <Check className="w-3.5 h-3.5" />
                          </Button>
                          <Button
                            size="icon"
                            variant="ghost"
                            className="h-7 w-7 text-muted-foreground"
                            onClick={cancelEdit}
                            title="Cancel"
                          >
                            <X className="w-3.5 h-3.5" />
                          </Button>
                        </div>
                      ) : (
                        <div className="flex items-center justify-end gap-1">
                          <Button
                            size="icon"
                            variant="ghost"
                            className="h-7 w-7 text-muted-foreground hover:text-foreground"
                            onClick={() => startEdit(v)}
                            title="Edit Vendor Agent"
                          >
                            <Edit2 className="w-3.5 h-3.5" />
                          </Button>
                          {v.hasCompletedAudits ? (
                            <Tooltip>
                              <TooltipTrigger asChild>
                                <span className="inline-flex p-1.5 text-muted-foreground/40 cursor-not-allowed">
                                  <Ban className="w-3.5 h-3.5" />
                                </span>
                              </TooltipTrigger>
                              <TooltipContent side="top">
                                <p className="text-xs">
                                  Cannot delete: auditor has completed audits
                                </p>
                              </TooltipContent>
                            </Tooltip>
                          ) : (
                            <Button
                              size="icon"
                              variant="ghost"
                              className="h-7 w-7 text-destructive hover:text-destructive/90"
                              onClick={() => handleDeleteVariable(v)}
                              title="Delete Vendor Agent"
                            >
                              <Trash2 className="w-3.5 h-3.5" />
                            </Button>
                          )}
                        </div>
                      )}
                    </TableCell>
                  </TableRow>
                ))
              )}
            </TableBody>
          </Table>
        </div>
      </CardContent>
    </Card>
  );
};
