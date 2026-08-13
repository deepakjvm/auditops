import {
  Edit,
  SimpleForm,
  Show,
  RecordField,
  AutocompleteArrayInput,
  ReferenceArrayInput,
  ReferenceInput,
  AutocompleteInput,
} from "@/components/admin";
import { required } from "ra-core";
import { useParams } from "react-router";

export const AssignAuditors = () => {
  const { auditId } = useParams();

  return (
    <div>
      <Show id={auditId} title="Assign auditors">
        <div className="flex gap-12 mb-4">
          <div className="flex flex-col gap-2">
            <RecordField source="partyName" />
            <RecordField label="Distributor Id" source="distributorId" />
            <RecordField source="contactNum" label="Phone no." />
            <RecordField source="type" />
          </div>
          <div className="flex flex-col gap-2">
            <RecordField source="state" />
            <RecordField source="city" />
            <RecordField source="zone" />
            <RecordField source="address" />
          </div>
        </div>
      </Show>

      <Edit
        id={auditId}
        title=""
        actions=""
        transform={(data) => ({
          internalEmployeeIds: data.internalEmployeeIds,
          vendorId: data.vendorId,
        })}
      >
        <SimpleForm>
          <ReferenceArrayInput
            source="internalEmployeeIds"
            reference="pendingAudits/getAvailableInternalEmployees"
          >
            <AutocompleteArrayInput
              label="Internal employees"
              optionText={(choice) =>
                choice ? `${choice.firstName} ${choice.lastName}` : ""
              }
            />
          </ReferenceArrayInput>

          <ReferenceInput source="vendorId" reference="vendors">
            <AutocompleteInput label="Vendors" />
          </ReferenceInput>
        </SimpleForm>
      </Edit>
    </div>
  );
};
