import { Upload } from "lucide-react";
import { Button } from "@/components/ui/button";
import { useRef } from "react";

const ImportButton = () => {
  const inputRef = useRef(null);

  const handleFile = async (event) => {
    const formData = new FormData();
    formData.append("excel", event.target.files[0]);
    await fetch("http://localhost:8080/api/audits/import", {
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

export default ImportButton;
