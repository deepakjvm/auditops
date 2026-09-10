import { Upload } from "lucide-react";
import { useRef } from "react";

import { Button } from "@/components/ui/button";

import { apiUrl } from "../dataProvider";

export const ImportButton = () => {
  const inputRef = useRef(null);

  const handleFile = async (event) => {
    const formData = new FormData();
    formData.append("excel", event.target.files[0]);
    await fetch(`${apiUrl}/audits/import`, {
      method: "POST",
      body: formData
    });
  };

  return (
    <div>
      <input ref={inputRef} type="file" hidden onChange={handleFile} />

      <Button
        variant="outline"
        onClick={() => inputRef.current.click()}
        className="cursor-pointer"
      >
        <Upload />
        Import
      </Button>
    </div>
  );
};
