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
import { Plus, Trash2, Edit2, Check, X, Users } from "lucide-react";

interface VariableItem {
  id: number;
  name: string;
  phoneNum: string;
  vendorId?: number;
}

interface VariableManagerProps {
  vendorId: number | string;
  vendorName?: string;
}

export const VariableManager = ({
  vendorId,
  vendorName,
}: VariableManagerProps) => {
  const dataProvider = useDataProvider();
  const notify = useNotify();

  const [newName, setNewName] = useState("");
  const [newPhone, setNewPhone] = useState("");
  const [isAdding, setIsAdding] = useState(false);

  const [editingId, setEditingId] = useState<number | null>(null);
  const [editName, setEditName] = useState("");
  const [editPhone, setEditPhone] = useState("");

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

    if (newPhone.trim() && !/^[0-9]{10}$/.test(newPhone.trim())) {
      notify("Phone number must be a 10-digit number", { type: "warning" });
      return;
    }

    setIsAdding(true);
    try {
      await dataProvider.create("variables", {
        data: {
          name: trimmedName,
          phoneNum: newPhone.trim(),
          vendorId: numericVendorId,
        },
      });
      notify("Vendor agent added successfully", { type: "info" });
      setNewName("");
      setNewPhone("");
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
  };

  const cancelEdit = () => {
    setEditingId(null);
    setEditName("");
    setEditPhone("");
  };

  const handleSaveEdit = async (id: number) => {
    const trimmed = editName.trim();
    if (!trimmed) return;

    if (editPhone.trim() && !/^[0-9]{10}$/.test(editPhone.trim())) {
      notify("Phone number must be a 10-digit number", { type: "warning" });
      return;
    }

    try {
      await dataProvider.update("variables", {
        id,
        data: {
          name: trimmed,
          phoneNum: editPhone.trim(),
          vendorId: numericVendorId,
        },
        previousData: { id },
      });
      notify("Vendor agent updated successfully", { type: "info" });
      setEditingId(null);
      refetch();
    } catch (err: unknown) {
      const msg =
        err instanceof Error ? err.message : "Failed to update vendor agent";
      notify(msg, { type: "warning" });
    }
  };

  const handleDeleteVariable = async (v: VariableItem) => {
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
        <form onSubmit={handleAddVariable} className="flex flex-wrap gap-2 max-w-xl">
          <Input
            placeholder="Auditor Name..."
            value={newName}
            onChange={(e) => setNewName(e.target.value)}
            disabled={isAdding}
            className="flex-1 min-w-[160px]"
          />
          <Input
            placeholder="Phone Number..."
            value={newPhone}
            onChange={(e) => setNewPhone(e.target.value)}
            disabled={isAdding}
            className="flex-1 min-w-[160px]"
          />
          <Button type="submit" disabled={isAdding || !newName.trim()} size="sm">
            <Plus className="w-4 h-4 mr-1" />
            Add Vendor Agent
          </Button>
        </form>

        {/* Vendor Agents Table */}
        <div className="border rounded-md overflow-hidden">
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead className="w-16">ID</TableHead>
                <TableHead>Auditor Name</TableHead>
                <TableHead>Phone No.</TableHead>
                <TableHead className="w-28 text-right">Actions</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {isPending ? (
                <TableRow>
                  <TableCell
                    colSpan={4}
                    className="text-center py-4 text-muted-foreground"
                  >
                    Loading vendor agents...
                  </TableCell>
                </TableRow>
              ) : !variables || variables.length === 0 ? (
                <TableRow>
                  <TableCell
                    colSpan={4}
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
                          className="h-8 text-sm"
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
                        <span className="font-medium">{v.name}</span>
                      )}
                    </TableCell>
                    <TableCell>
                      {editingId === v.id ? (
                        <Input
                          value={editPhone}
                          onChange={(e) => setEditPhone(e.target.value)}
                          className="h-8 text-sm"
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
                        <span className="text-muted-foreground text-sm">
                          {v.phoneNum || "—"}
                        </span>
                      )}
                    </TableCell>
                    <TableCell className="text-right">
                      {editingId === v.id ? (
                        <div className="flex items-center justify-end gap-1">
                          <Button
                            size="icon"
                            variant="ghost"
                            className="h-8 w-8 text-green-600 hover:text-green-700"
                            onClick={() => handleSaveEdit(v.id)}
                            title="Save"
                          >
                            <Check className="w-4 h-4" />
                          </Button>
                          <Button
                            size="icon"
                            variant="ghost"
                            className="h-8 w-8 text-muted-foreground"
                            onClick={cancelEdit}
                            title="Cancel"
                          >
                            <X className="w-4 h-4" />
                          </Button>
                        </div>
                      ) : (
                        <div className="flex items-center justify-end gap-1">
                          <Button
                            size="icon"
                            variant="ghost"
                            className="h-8 w-8 text-muted-foreground hover:text-foreground"
                            onClick={() => startEdit(v)}
                            title="Edit Vendor Agent"
                          >
                            <Edit2 className="w-3.5 h-3.5" />
                          </Button>
                          <Button
                            size="icon"
                            variant="ghost"
                            className="h-8 w-8 text-destructive hover:text-destructive/90"
                            onClick={() => handleDeleteVariable(v)}
                            title="Delete Vendor Agent"
                          >
                            <Trash2 className="w-3.5 h-3.5" />
                          </Button>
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
