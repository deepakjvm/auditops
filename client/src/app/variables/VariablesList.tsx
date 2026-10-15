import { useState, useMemo } from "react";
import { Link, useSearchParams } from "react-router";
import { useDataProvider, useNotify, useGetList } from "ra-core";
import { Breadcrumb } from "@/components/admin";
import { Confirm } from "@/components/admin/confirm";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import {
  Tooltip,
  TooltipContent,
  TooltipTrigger,
} from "@/components/ui/tooltip";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import {
  Building2,
  UserCheck,
  Plus,
  Pencil,
  Trash2,
  Search,
  CheckCircle2,
  Ban,
  MapPin,
  Phone,
  Mail,
  IndianRupee,
} from "lucide-react";
import { Variable, Freelancer, Vendor } from "../types";

export const VariablesList = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const tabParam = searchParams.get("tab");
  const activeTab = tabParam === "freelancers" ? "freelancers" : "vendor-employees";

  const handleTabChange = (value: string) => {
    setSearchParams(
      (prev) => {
        const next = new URLSearchParams(prev);
        next.set("tab", value);
        return next;
      },
      { replace: true }
    );
  };

  return (
    <div className="flex flex-col gap-4 pb-8">
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Variables</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>

      <div className="flex flex-col gap-1">
        <h1 className="text-2xl font-bold tracking-tight">Variables Management</h1>
        <p className="text-sm text-muted-foreground">
          Manage vendor employees and freelancers, assign locations, fees, and review completed audit status.
        </p>
      </div>

      <Tabs value={activeTab} onValueChange={handleTabChange} className="w-full">
        <TabsList className="grid w-full max-w-md grid-cols-2">
          <TabsTrigger value="vendor-employees" className="flex items-center gap-2">
            <Building2 className="w-4 h-4" />
            Vendor Employees
          </TabsTrigger>
          <TabsTrigger value="freelancers" className="flex items-center gap-2">
            <UserCheck className="w-4 h-4" />
            Freelancers
          </TabsTrigger>
        </TabsList>

        <TabsContent value="vendor-employees" className="pt-3">
          <VendorEmployeesTab />
        </TabsContent>

        <TabsContent value="freelancers" className="pt-3">
          <FreelancersTab />
        </TabsContent>
      </Tabs>
    </div>
  );
};

// ==========================================
// 1. VENDOR EMPLOYEES TAB
// ==========================================
const VendorEmployeesTab = () => {
  const dataProvider = useDataProvider();
  const notify = useNotify();

  const [searchQuery, setSearchQuery] = useState("");
  const [vendorFilter, setVendorFilter] = useState<string>("all");

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editingItem, setEditingItem] = useState<Variable | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  // Form fields
  const [formName, setFormName] = useState("");
  const [formPhone, setFormPhone] = useState("");
  const [formVendorId, setFormVendorId] = useState<string>("");
  const [formLocation, setFormLocation] = useState("");
  const [formEmail, setFormEmail] = useState("");
  const [formError, setFormError] = useState<string | null>(null);

  // Delete confirm
  const [deleteConfirmOpen, setDeleteConfirmOpen] = useState(false);
  const [itemToDelete, setItemToDelete] = useState<Variable | null>(null);
  const [isDeleting, setIsDeleting] = useState(false);

  // Fetch vendors for dropdown / badge
  const { data: vendors } = useGetList<Vendor>("vendors", {
    pagination: { page: 1, perPage: 200 },
    sort: { field: "name", order: "ASC" },
  });

  // Map of vendorId -> vendorName
  const vendorMap = useMemo(() => {
    const map = new Map<number, string>();
    if (vendors) {
      for (const v of vendors) {
        map.set(v.id, v.name);
      }
    }
    return map;
  }, [vendors]);

  const queryFilter: Record<string, any> = {};
  if (searchQuery.trim()) {
    queryFilter.q = searchQuery.trim();
  }
  if (vendorFilter !== "all") {
    queryFilter.vendorId = Number(vendorFilter);
  }

  const {
    data: variables,
    isPending,
    refetch,
  } = useGetList<Variable>("variables", {
    pagination: { page: 1, perPage: 100 },
    sort: { field: "name", order: "ASC" },
    filter: queryFilter,
  });

  const handleOpenAdd = () => {
    setEditingItem(null);
    setFormName("");
    setFormPhone("");
    setFormVendorId(vendors && vendors.length > 0 ? String(vendors[0].id) : "");
    setFormLocation("");
    setFormEmail("");
    setFormError(null);
    setDialogOpen(true);
  };

  const handleOpenEdit = (item: Variable) => {
    setEditingItem(item);
    setFormName(item.name || "");
    setFormPhone(item.phoneNum || "");
    setFormVendorId(item.vendorId ? String(item.vendorId) : item.vendor?.id ? String(item.vendor.id) : "");
    setFormLocation(item.location || "");
    setFormEmail(item.email || "");
    setFormError(null);
    setDialogOpen(true);
  };

  const validatePhone = (phone: string): boolean => {
    // 10 digits (allowing spaces/dashes)
    const digits = phone.replace(/\D/g, "");
    return digits.length === 10;
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setFormError(null);

    const nameTrim = formName.trim();
    if (!nameTrim) {
      setFormError("Name is mandatory.");
      return;
    }

    const phoneTrim = formPhone.trim();
    if (!phoneTrim) {
      setFormError("Phone number is mandatory.");
      return;
    }

    if (!validatePhone(phoneTrim)) {
      setFormError("Please enter a valid 10-digit phone number.");
      return;
    }

    if (!formVendorId) {
      setFormError("Please select a vendor.");
      return;
    }

    setIsSubmitting(true);
    try {
      const payload = {
        name: nameTrim,
        phoneNum: phoneTrim,
        vendorId: Number(formVendorId),
        location: formLocation.trim() || null,
        email: formEmail.trim() || null,
      };

      if (editingItem) {
        await dataProvider.update("variables", {
          id: editingItem.id,
          data: payload,
          previousData: editingItem,
        });
        notify("Vendor employee updated successfully", { type: "info" });
      } else {
        await dataProvider.create("variables", {
          data: payload,
        });
        notify("Vendor employee created successfully", { type: "info" });
      }
      setDialogOpen(false);
      refetch();
    } catch (err: any) {
      const msg = err?.message || err?.body?.message || "Failed to save vendor employee";
      setFormError(msg);
      notify(msg, { type: "warning" });
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleOpenDelete = (item: Variable) => {
    if (item.hasCompletedAudits) {
      notify("Cannot delete vendor employee who has completed audits", {
        type: "warning",
      });
      return;
    }
    setItemToDelete(item);
    setDeleteConfirmOpen(true);
  };

  const handleConfirmDelete = async () => {
    if (!itemToDelete) return;
    setIsDeleting(true);
    try {
      await dataProvider.delete("variables", {
        id: itemToDelete.id,
        previousData: itemToDelete,
      });
      notify("Vendor employee deleted successfully", { type: "info" });
      setDeleteConfirmOpen(false);
      setItemToDelete(null);
      refetch();
    } catch (err: any) {
      const msg = err?.message || err?.body?.message || "Cannot delete vendor employee";
      notify(msg, { type: "warning" });
    } finally {
      setIsDeleting(false);
    }
  };

  return (
    <Card>
      <CardHeader className="pb-3">
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
          <div>
            <CardTitle className="text-lg font-semibold flex items-center gap-2">
              <Building2 className="w-5 h-5 text-primary" />
              Vendor Employees
            </CardTitle>
            <CardDescription>
              Auditors employed by third-party vendors. PMs can assign them to audits or manage their details.
            </CardDescription>
          </div>
          <Button onClick={handleOpenAdd} className="flex items-center gap-1.5 self-start sm:self-auto">
            <Plus className="w-4 h-4" />
            Add Vendor Employee
          </Button>
        </div>

        {/* Filters */}
        <div className="flex flex-col sm:flex-row items-center gap-3 pt-3">
          <div className="relative w-full sm:w-72">
            <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground" />
            <Input
              type="search"
              placeholder="Search by name, phone, location..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              className="pl-8 bg-background"
            />
          </div>

          <div className="w-full sm:w-60">
            <Select value={vendorFilter} onValueChange={setVendorFilter}>
              <SelectTrigger className="bg-background">
                <SelectValue placeholder="All Vendors" />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="all">All Vendors</SelectItem>
                {vendors?.map((v) => (
                  <SelectItem key={v.id} value={String(v.id)}>
                    {v.name}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>
        </div>
      </CardHeader>

      <CardContent>
        {isPending ? (
          <div className="py-12 text-center text-sm text-muted-foreground">Loading vendor employees...</div>
        ) : !variables || variables.length === 0 ? (
          <div className="py-12 text-center text-sm text-muted-foreground">
            No vendor employees found matching your criteria.
          </div>
        ) : (
          <div className="rounded-md border">
            <Table>
              <TableHeader>
                <TableRow className="bg-muted/50">
                  <TableHead className="font-semibold">Name</TableHead>
                  <TableHead className="font-semibold">Phone no.</TableHead>
                  <TableHead className="font-semibold">Vendor</TableHead>
                  <TableHead className="font-semibold">Location</TableHead>
                  <TableHead className="font-semibold">Email</TableHead>
                  <TableHead className="font-semibold">Audit History</TableHead>
                  <TableHead className="text-right font-semibold">Actions</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {variables.map((item) => {
                  const vName =
                    item.vendor?.name ||
                    (item.vendorId ? vendorMap.get(item.vendorId) : null) ||
                    "Unknown Vendor";
                  return (
                    <TableRow key={item.id} className="hover:bg-muted/40">
                      <TableCell className="font-medium text-foreground">{item.name}</TableCell>
                      <TableCell>
                        <span className="flex items-center gap-1.5 text-xs text-muted-foreground">
                          <Phone className="w-3.5 h-3.5" />
                          {item.phoneNum}
                        </span>
                      </TableCell>
                      <TableCell>
                        <Badge variant="outline" className="font-normal text-xs bg-secondary/50">
                          {vName}
                        </Badge>
                      </TableCell>
                      <TableCell>
                        {item.location ? (
                          <span className="flex items-center gap-1 text-xs">
                            <MapPin className="w-3.5 h-3.5 text-muted-foreground" />
                            {item.location}
                          </span>
                        ) : (
                          <span className="text-xs text-muted-foreground italic">-</span>
                        )}
                      </TableCell>
                      <TableCell>
                        {item.email ? (
                          <span className="flex items-center gap-1 text-xs text-muted-foreground">
                            <Mail className="w-3.5 h-3.5" />
                            {item.email}
                          </span>
                        ) : (
                          <span className="text-xs text-muted-foreground italic">-</span>
                        )}
                      </TableCell>
                      <TableCell>
                        {item.hasCompletedAudits ? (
                          <Badge
                            variant="secondary"
                            className="bg-emerald-50 text-emerald-700 border border-emerald-200 text-xs font-medium flex items-center gap-1 w-fit"
                          >
                            <CheckCircle2 className="w-3 h-3 text-emerald-600" />
                            Completed Audits
                          </Badge>
                        ) : (
                          <span className="text-xs text-muted-foreground">No completed audits</span>
                        )}
                      </TableCell>
                      <TableCell className="text-right">
                        <div className="flex items-center justify-end gap-1">
                          <Button
                            variant="ghost"
                            size="sm"
                            onClick={() => handleOpenEdit(item)}
                            className="h-8 w-8 p-0"
                            title="Edit employee"
                          >
                            <Pencil className="w-4 h-4 text-muted-foreground hover:text-foreground" />
                          </Button>

                          {item.hasCompletedAudits ? (
                            <Tooltip>
                              <TooltipTrigger asChild>
                                <span>
                                  <Button
                                    variant="ghost"
                                    size="sm"
                                    disabled
                                    className="h-8 w-8 p-0 opacity-40 cursor-not-allowed"
                                  >
                                    <Trash2 className="w-4 h-4 text-destructive" />
                                  </Button>
                                </span>
                              </TooltipTrigger>
                              <TooltipContent side="top">
                                <p className="text-xs">Cannot delete: this auditor has completed audits.</p>
                              </TooltipContent>
                            </Tooltip>
                          ) : (
                            <Button
                              variant="ghost"
                              size="sm"
                              onClick={() => handleOpenDelete(item)}
                              className="h-8 w-8 p-0 text-destructive hover:text-destructive hover:bg-destructive/10"
                              title="Delete employee"
                            >
                              <Trash2 className="w-4 h-4" />
                            </Button>
                          )}
                        </div>
                      </TableCell>
                    </TableRow>
                  );
                })}
              </TableBody>
            </Table>
          </div>
        )}
      </CardContent>

      {/* Add / Edit Dialog */}
      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent className="sm:max-w-md">
          <form onSubmit={handleSave}>
            <DialogHeader>
              <DialogTitle>
                {editingItem ? "Edit Vendor Employee" : "Add Vendor Employee"}
              </DialogTitle>
              <DialogDescription>
                {editingItem
                  ? "Update vendor employee information."
                  : "Enter the details to register a new vendor employee."}
              </DialogDescription>
            </DialogHeader>

            <div className="grid gap-4 py-4">
              {formError && (
                <div className="p-3 text-xs bg-destructive/10 border border-destructive/20 text-destructive rounded-md flex items-center gap-2">
                  <Ban className="w-4 h-4 shrink-0" />
                  <span>{formError}</span>
                </div>
              )}

              <div className="grid gap-1.5">
                <Label htmlFor="v-name" className="text-xs font-semibold">
                  Name <span className="text-destructive">*</span>
                </Label>
                <Input
                  id="v-name"
                  value={formName}
                  onChange={(e) => setFormName(e.target.value)}
                  placeholder="e.g. Rahul Sharma"
                  required
                />
              </div>

              <div className="grid gap-1.5">
                <Label htmlFor="v-phone" className="text-xs font-semibold">
                  Phone Number <span className="text-destructive">*</span>
                </Label>
                <Input
                  id="v-phone"
                  value={formPhone}
                  onChange={(e) => setFormPhone(e.target.value)}
                  placeholder="e.g. 9876543210"
                  required
                />
              </div>

              <div className="grid gap-1.5">
                <Label htmlFor="v-vendor" className="text-xs font-semibold">
                  Vendor <span className="text-destructive">*</span>
                </Label>
                <Select value={formVendorId} onValueChange={setFormVendorId}>
                  <SelectTrigger id="v-vendor">
                    <SelectValue placeholder="Select existing vendor..." />
                  </SelectTrigger>
                  <SelectContent>
                    {vendors?.map((v) => (
                      <SelectItem key={v.id} value={String(v.id)}>
                        {v.name}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
                <p className="text-[11px] text-muted-foreground">
                  Select from existing vendors. Vendors cannot be created or edited here.
                </p>
              </div>

              <div className="grid gap-1.5">
                <Label htmlFor="v-location" className="text-xs font-semibold">
                  Location
                </Label>
                <Input
                  id="v-location"
                  value={formLocation}
                  onChange={(e) => setFormLocation(e.target.value)}
                  placeholder="e.g. Mumbai, Andheri East"
                />
              </div>

              <div className="grid gap-1.5">
                <Label htmlFor="v-email" className="text-xs font-semibold">
                  Email
                </Label>
                <Input
                  id="v-email"
                  type="email"
                  value={formEmail}
                  onChange={(e) => setFormEmail(e.target.value)}
                  placeholder="e.g. rahul@vendor.com"
                />
              </div>
            </div>

            <DialogFooter className="gap-2 sm:gap-0">
              <Button
                type="button"
                variant="outline"
                onClick={() => setDialogOpen(false)}
                disabled={isSubmitting}
              >
                Cancel
              </Button>
              <Button type="submit" disabled={isSubmitting}>
                {isSubmitting ? "Saving..." : editingItem ? "Update Employee" : "Create Employee"}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      {/* Delete Confirmation */}
      <Confirm
        isOpen={deleteConfirmOpen}
        loading={isDeleting}
        title="Delete Vendor Employee"
        content={`Are you sure you want to delete vendor employee "${itemToDelete?.name}"? This action cannot be undone.`}
        onConfirm={handleConfirmDelete}
        onClose={() => setDeleteConfirmOpen(false)}
      />
    </Card>
  );
};

// ==========================================
// 2. FREELANCERS TAB
// ==========================================
const FreelancersTab = () => {
  const dataProvider = useDataProvider();
  const notify = useNotify();

  const [searchQuery, setSearchQuery] = useState("");

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editingItem, setEditingItem] = useState<Freelancer | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  // Form fields
  const [formName, setFormName] = useState("");
  const [formPhone, setFormPhone] = useState("");
  const [formLocation, setFormLocation] = useState("");
  const [formFee, setFormFee] = useState<string>("");
  const [formEmail, setFormEmail] = useState("");
  const [formError, setFormError] = useState<string | null>(null);

  // Delete confirm
  const [deleteConfirmOpen, setDeleteConfirmOpen] = useState(false);
  const [itemToDelete, setItemToDelete] = useState<Freelancer | null>(null);
  const [isDeleting, setIsDeleting] = useState(false);

  const queryFilter: Record<string, any> = {};
  if (searchQuery.trim()) {
    queryFilter.q = searchQuery.trim();
  }

  const {
    data: freelancers,
    isPending,
    refetch,
  } = useGetList<Freelancer>("freelancers", {
    pagination: { page: 1, perPage: 100 },
    sort: { field: "name", order: "ASC" },
    filter: queryFilter,
  });

  const handleOpenAdd = () => {
    setEditingItem(null);
    setFormName("");
    setFormPhone("");
    setFormLocation("");
    setFormFee("");
    setFormEmail("");
    setFormError(null);
    setDialogOpen(true);
  };

  const handleOpenEdit = (item: Freelancer) => {
    setEditingItem(item);
    setFormName(item.name || "");
    setFormPhone(item.phoneNum || "");
    setFormLocation(item.location || "");
    setFormFee(item.fee !== undefined && item.fee !== null ? String(item.fee) : "");
    setFormEmail(item.email || "");
    setFormError(null);
    setDialogOpen(true);
  };

  const validatePhone = (phone: string): boolean => {
    const digits = phone.replace(/\D/g, "");
    return digits.length === 10;
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setFormError(null);

    const nameTrim = formName.trim();
    if (!nameTrim) {
      setFormError("Name is mandatory.");
      return;
    }

    const phoneTrim = formPhone.trim();
    if (!phoneTrim) {
      setFormError("Phone number is mandatory.");
      return;
    }

    if (!validatePhone(phoneTrim)) {
      setFormError("Please enter a valid 10-digit phone number.");
      return;
    }

    const feeTrim = formFee.trim();
    if (!feeTrim) {
      setFormError("Fee is mandatory.");
      return;
    }

    const numericFee = Number(feeTrim);
    if (isNaN(numericFee) || numericFee < 0) {
      setFormError("Please enter a valid non-negative fee.");
      return;
    }

    setIsSubmitting(true);
    try {
      const payload: Record<string, any> = {
        name: nameTrim,
        phoneNum: phoneTrim,
        location: formLocation.trim() || null,
        fee: numericFee,
        email: formEmail.trim() || null,
      };

      if (editingItem) {
        await dataProvider.update("freelancers", {
          id: editingItem.id,
          data: payload,
          previousData: editingItem,
        });
        notify("Freelancer updated successfully", { type: "info" });
      } else {
        await dataProvider.create("freelancers", {
          data: payload,
        });
        notify("Freelancer created successfully", { type: "info" });
      }
      setDialogOpen(false);
      refetch();
    } catch (err: any) {
      const msg = err?.message || err?.body?.message || "Failed to save freelancer";
      setFormError(msg);
      notify(msg, { type: "warning" });
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleOpenDelete = (item: Freelancer) => {
    if (item.hasCompletedAudits) {
      notify("Cannot delete freelancer who has completed audits", {
        type: "warning",
      });
      return;
    }
    setItemToDelete(item);
    setDeleteConfirmOpen(true);
  };

  const handleConfirmDelete = async () => {
    if (!itemToDelete) return;
    setIsDeleting(true);
    try {
      await dataProvider.delete("freelancers", {
        id: itemToDelete.id,
        previousData: itemToDelete,
      });
      notify("Freelancer deleted successfully", { type: "info" });
      setDeleteConfirmOpen(false);
      setItemToDelete(null);
      refetch();
    } catch (err: any) {
      const msg = err?.message || err?.body?.message || "Cannot delete freelancer";
      notify(msg, { type: "warning" });
    } finally {
      setIsDeleting(false);
    }
  };

  return (
    <Card>
      <CardHeader className="pb-3">
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
          <div>
            <CardTitle className="text-lg font-semibold flex items-center gap-2">
              <UserCheck className="w-5 h-5 text-primary" />
              Freelancers
            </CardTitle>
            <CardDescription>
              Independent freelance auditors. Manage their contact details, locations, and audit fees.
            </CardDescription>
          </div>
          <Button onClick={handleOpenAdd} className="flex items-center gap-1.5 self-start sm:self-auto">
            <Plus className="w-4 h-4" />
            Add Freelancer
          </Button>
        </div>

        {/* Search */}
        <div className="flex flex-col sm:flex-row items-center gap-3 pt-3">
          <div className="relative w-full sm:w-80">
            <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground" />
            <Input
              type="search"
              placeholder="Search by name, phone, location, email..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              className="pl-8 bg-background"
            />
          </div>
        </div>
      </CardHeader>

      <CardContent>
        {isPending ? (
          <div className="py-12 text-center text-sm text-muted-foreground">Loading freelancers...</div>
        ) : !freelancers || freelancers.length === 0 ? (
          <div className="py-12 text-center text-sm text-muted-foreground">
            No freelancers found matching your criteria.
          </div>
        ) : (
          <div className="rounded-md border">
            <Table>
              <TableHeader>
                <TableRow className="bg-muted/50">
                  <TableHead className="font-semibold">Name</TableHead>
                  <TableHead className="font-semibold">Phone no.</TableHead>
                  <TableHead className="font-semibold">Location</TableHead>
                  <TableHead className="font-semibold">Fee</TableHead>
                  <TableHead className="font-semibold">Email</TableHead>
                  <TableHead className="font-semibold">Audit History</TableHead>
                  <TableHead className="text-right font-semibold">Actions</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {freelancers.map((item) => (
                  <TableRow key={item.id} className="hover:bg-muted/40">
                    <TableCell className="font-medium text-foreground">{item.name}</TableCell>
                    <TableCell>
                      <span className="flex items-center gap-1.5 text-xs text-muted-foreground">
                        <Phone className="w-3.5 h-3.5" />
                        {item.phoneNum}
                      </span>
                    </TableCell>
                    <TableCell>
                      {item.location ? (
                        <span className="flex items-center gap-1 text-xs">
                          <MapPin className="w-3.5 h-3.5 text-muted-foreground" />
                          {item.location}
                        </span>
                      ) : (
                        <span className="text-xs text-muted-foreground italic">-</span>
                      )}
                    </TableCell>
                    <TableCell>
                      {item.fee !== undefined && item.fee !== null ? (
                        <span className="inline-flex items-center text-xs font-semibold text-foreground">
                          <IndianRupee className="w-3 h-3 mr-0.5 text-muted-foreground" />
                          {item.fee.toLocaleString("en-IN")}
                        </span>
                      ) : (
                        <span className="text-xs text-muted-foreground italic">-</span>
                      )}
                    </TableCell>
                    <TableCell>
                      {item.email ? (
                        <span className="flex items-center gap-1 text-xs text-muted-foreground">
                          <Mail className="w-3.5 h-3.5" />
                          {item.email}
                        </span>
                      ) : (
                        <span className="text-xs text-muted-foreground italic">-</span>
                      )}
                    </TableCell>
                    <TableCell>
                      {item.hasCompletedAudits ? (
                        <Badge
                          variant="secondary"
                          className="bg-emerald-50 text-emerald-700 border border-emerald-200 text-xs font-medium flex items-center gap-1 w-fit"
                        >
                          <CheckCircle2 className="w-3 h-3 text-emerald-600" />
                          Completed Audits
                        </Badge>
                      ) : (
                        <span className="text-xs text-muted-foreground">No completed audits</span>
                      )}
                    </TableCell>
                    <TableCell className="text-right">
                      <div className="flex items-center justify-end gap-1">
                        <Button
                          variant="ghost"
                          size="sm"
                          onClick={() => handleOpenEdit(item)}
                          className="h-8 w-8 p-0"
                          title="Edit freelancer"
                        >
                          <Pencil className="w-4 h-4 text-muted-foreground hover:text-foreground" />
                        </Button>

                        {item.hasCompletedAudits ? (
                          <Tooltip>
                            <TooltipTrigger asChild>
                              <span>
                                <Button
                                  variant="ghost"
                                  size="sm"
                                  disabled
                                  className="h-8 w-8 p-0 opacity-40 cursor-not-allowed"
                                >
                                  <Trash2 className="w-4 h-4 text-destructive" />
                                </Button>
                              </span>
                            </TooltipTrigger>
                            <TooltipContent side="top">
                              <p className="text-xs">Cannot delete: this auditor has completed audits.</p>
                            </TooltipContent>
                          </Tooltip>
                        ) : (
                          <Button
                            variant="ghost"
                            size="sm"
                            onClick={() => handleOpenDelete(item)}
                            className="h-8 w-8 p-0 text-destructive hover:text-destructive hover:bg-destructive/10"
                            title="Delete freelancer"
                          >
                            <Trash2 className="w-4 h-4" />
                          </Button>
                        )}
                      </div>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>
        )}
      </CardContent>

      {/* Add / Edit Dialog */}
      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent className="sm:max-w-md">
          <form onSubmit={handleSave}>
            <DialogHeader>
              <DialogTitle>
                {editingItem ? "Edit Freelancer" : "Add Freelancer"}
              </DialogTitle>
              <DialogDescription>
                {editingItem
                  ? "Update freelancer auditor information."
                  : "Enter details to register a new freelance auditor."}
              </DialogDescription>
            </DialogHeader>

            <div className="grid gap-4 py-4">
              {formError && (
                <div className="p-3 text-xs bg-destructive/10 border border-destructive/20 text-destructive rounded-md flex items-center gap-2">
                  <Ban className="w-4 h-4 shrink-0" />
                  <span>{formError}</span>
                </div>
              )}

              <div className="grid gap-1.5">
                <Label htmlFor="f-name" className="text-xs font-semibold">
                  Name <span className="text-destructive">*</span>
                </Label>
                <Input
                  id="f-name"
                  value={formName}
                  onChange={(e) => setFormName(e.target.value)}
                  placeholder="e.g. Vikramaditya Roy"
                  required
                />
              </div>

              <div className="grid gap-1.5">
                <Label htmlFor="f-phone" className="text-xs font-semibold">
                  Phone Number <span className="text-destructive">*</span>
                </Label>
                <Input
                  id="f-phone"
                  value={formPhone}
                  onChange={(e) => setFormPhone(e.target.value)}
                  placeholder="e.g. 9876543210"
                  required
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div className="grid gap-1.5">
                  <Label htmlFor="f-location" className="text-xs font-semibold">
                    Location
                  </Label>
                  <Input
                    id="f-location"
                    value={formLocation}
                    onChange={(e) => setFormLocation(e.target.value)}
                    placeholder="e.g. Delhi NCR"
                  />
                </div>

                <div className="grid gap-1.5">
                  <Label htmlFor="f-fee" className="text-xs font-semibold">
                    Fee (₹) <span className="text-destructive">*</span>
                  </Label>
                  <Input
                    id="f-fee"
                    type="number"
                    min="0"
                    step="100"
                    value={formFee}
                    onChange={(e) => setFormFee(e.target.value)}
                    placeholder="e.g. 1500"
                    required
                  />
                </div>
              </div>

              <div className="grid gap-1.5">
                <Label htmlFor="f-email" className="text-xs font-semibold">
                  Email
                </Label>
                <Input
                  id="f-email"
                  type="email"
                  value={formEmail}
                  onChange={(e) => setFormEmail(e.target.value)}
                  placeholder="e.g. freelancer@adjectus.com"
                />
              </div>
            </div>

            <DialogFooter className="gap-2 sm:gap-0">
              <Button
                type="button"
                variant="outline"
                onClick={() => setDialogOpen(false)}
                disabled={isSubmitting}
              >
                Cancel
              </Button>
              <Button type="submit" disabled={isSubmitting}>
                {isSubmitting ? "Saving..." : editingItem ? "Update Freelancer" : "Create Freelancer"}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>


      {/* Delete Confirmation */}
      <Confirm
        isOpen={deleteConfirmOpen}
        loading={isDeleting}
        title="Delete Freelancer"
        content={`Are you sure you want to delete freelancer "${itemToDelete?.name}"? This action cannot be undone.`}
        onConfirm={handleConfirmDelete}
        onClose={() => setDeleteConfirmOpen(false)}
      />
    </Card>
  );
};
