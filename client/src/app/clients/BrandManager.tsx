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
import { Plus, Trash2, Edit2, Check, X, Tag } from "lucide-react";

interface BrandItem {
  id: number;
  name: string;
  clientId?: number;
}

interface BrandManagerProps {
  clientId: number | string;
  clientName?: string;
}

export const BrandManager = ({ clientId, clientName }: BrandManagerProps) => {
  const dataProvider = useDataProvider();
  const notify = useNotify();

  const [newBrandName, setNewBrandName] = useState("");
  const [isAdding, setIsAdding] = useState(false);
  const [editingId, setEditingId] = useState<number | null>(null);
  const [editName, setEditName] = useState("");

  const numericClientId = Number(clientId);

  const { data: brands, isPending, refetch } = useGetList<BrandItem>("brands", {
    filter: { clientId: numericClientId },
    pagination: { page: 1, perPage: 100 },
    sort: { field: "name", order: "ASC" },
  });

  const handleAddBrand = async (e: React.FormEvent) => {
    e.preventDefault();
    const trimmed = newBrandName.trim();
    if (!trimmed) return;

    setIsAdding(true);
    try {
      await dataProvider.create("brands", {
        data: { name: trimmed, clientId: numericClientId },
      });
      notify("Brand added successfully", { type: "info" });
      setNewBrandName("");
      refetch();
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : "Failed to add brand";
      notify(msg, { type: "warning" });
    } finally {
      setIsAdding(false);
    }
  };

  const startEdit = (brand: BrandItem) => {
    setEditingId(brand.id);
    setEditName(brand.name);
  };

  const cancelEdit = () => {
    setEditingId(null);
    setEditName("");
  };

  const handleSaveEdit = async (id: number) => {
    const trimmed = editName.trim();
    if (!trimmed) return;

    try {
      await dataProvider.update("brands", {
        id,
        data: { name: trimmed, clientId: numericClientId },
        previousData: { id },
      });
      notify("Brand updated successfully", { type: "info" });
      setEditingId(null);
      refetch();
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : "Failed to update brand";
      notify(msg, { type: "warning" });
    }
  };

  const handleDeleteBrand = async (brand: BrandItem) => {
    if (!window.confirm(`Are you sure you want to delete brand "${brand.name}"?`)) {
      return;
    }

    try {
      await dataProvider.delete("brands", {
        id: brand.id,
        previousData: brand,
      });
      notify("Brand deleted", { type: "info" });
      refetch();
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : "Failed to delete brand";
      notify(msg, { type: "warning" });
    }
  };

  return (
    <Card className="w-full">
      <CardHeader>
        <div className="flex items-center gap-2">
          <Tag className="w-5 h-5 text-primary" />
          <CardTitle className="text-lg">
            Brands {clientName ? `for ${clientName}` : ""}
          </CardTitle>
        </div>
        <CardDescription>
          Manage brands associated with this client. Changes are saved immediately.
        </CardDescription>
      </CardHeader>
      <CardContent className="flex flex-col gap-6">
        {/* Add Brand Form */}
        <form onSubmit={handleAddBrand} className="flex gap-2 max-w-md">
          <Input
            placeholder="New brand name..."
            value={newBrandName}
            onChange={(e) => setNewBrandName(e.target.value)}
            disabled={isAdding}
            className="flex-1"
          />
          <Button type="submit" disabled={isAdding || !newBrandName.trim()} size="sm">
            <Plus className="w-4 h-4 mr-1" />
            Add Brand
          </Button>
        </form>

        {/* Brands Table */}
        <div className="border rounded-md overflow-hidden">
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead className="w-20">ID</TableHead>
                <TableHead>Brand Name</TableHead>
                <TableHead className="w-32 text-right">Actions</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {isPending ? (
                <TableRow>
                  <TableCell colSpan={3} className="text-center py-4 text-muted-foreground">
                    Loading brands...
                  </TableCell>
                </TableRow>
              ) : !brands || brands.length === 0 ? (
                <TableRow>
                  <TableCell colSpan={3} className="text-center py-6 text-muted-foreground text-sm">
                    No brands found for this client. Add one above.
                  </TableCell>
                </TableRow>
              ) : (
                brands.map((brand) => (
                  <TableRow key={brand.id}>
                    <TableCell className="text-muted-foreground font-mono text-xs">
                      #{brand.id}
                    </TableCell>
                    <TableCell>
                      {editingId === brand.id ? (
                        <div className="flex items-center gap-2">
                          <Input
                            value={editName}
                            onChange={(e) => setEditName(e.target.value)}
                            className="h-8 text-sm max-w-xs"
                            autoFocus
                            onKeyDown={(e) => {
                              if (e.key === "Enter") {
                                e.preventDefault();
                                handleSaveEdit(brand.id);
                              } else if (e.key === "Escape") {
                                cancelEdit();
                              }
                            }}
                          />
                          <Button
                            size="icon"
                            variant="ghost"
                            className="h-8 w-8 text-green-600 hover:text-green-700"
                            onClick={() => handleSaveEdit(brand.id)}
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
                        <span className="font-medium">{brand.name}</span>
                      )}
                    </TableCell>
                    <TableCell className="text-right">
                      {editingId !== brand.id && (
                        <div className="flex items-center justify-end gap-1">
                          <Button
                            size="icon"
                            variant="ghost"
                            className="h-8 w-8 text-muted-foreground hover:text-foreground"
                            onClick={() => startEdit(brand)}
                            title="Edit Brand"
                          >
                            <Edit2 className="w-3.5 h-3.5" />
                          </Button>
                          <Button
                            size="icon"
                            variant="ghost"
                            className="h-8 w-8 text-destructive hover:text-destructive/90"
                            onClick={() => handleDeleteBrand(brand)}
                            title="Delete Brand"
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
