import * as React from "react";
import type {
  ComponentType,
  ReactElement,
  ReactNode,
  HTMLAttributes,
} from "react";
import { Children, isValidElement, useEffect } from "react";
import type { InputProps } from "ra-core";
import {
  FieldTitle,
  RecordContextProvider,
  shallowEqual,
  useInput,
  useTranslate,
} from "ra-core";
import type {
  DropzoneOptions,
  FileRejection,
  DropEvent,
  DropzoneInputProps,
} from "react-dropzone";
import { useDropzone } from "react-dropzone";
import { Loader2, XCircle } from "lucide-react";
import { toast } from "sonner";

import { cn } from "@/lib/utils";
import {
  isCompressibleImage,
  compressImageIfNeeded,
  isPdfFile,
  MAX_FILE_UPLOAD_SIZE_BYTES,
  MAX_RAW_PDF_UPLOAD_SIZE_BYTES,
  COMPRESSED_IMAGE_MAX_SIZE_BYTES,
  COMPRESSED_IMAGE_MAX_SIZE_MB,
} from "@/lib/imageCompression";
import { FormError, FormField, FormLabel } from "@/components/admin/form";
import { InputHelperText } from "@/components/admin/input-helper-text";
import { Button } from "@/components/ui/button.tsx";

/**
 * File upload input with drag-and-drop support and preview capabilities.
 *
 * Use `<FileInput>` for document uploads, images, PDFs, CSV files, or any file attachment field.
 * Powered by react-dropzone with support for multiple files, file type restrictions (accept), and
 * size constraints. Pass a child component (typically `<FileField>`) to render file previews.
 *
 * @see {@link https://marmelab.com/shadcn-admin-kit/docs/fileinput/ FileInput documentation}
 * @see {@link https://react-dropzone.js.org/ React Dropzone documentation}
 *
 * @example
 * import {
 *   Edit,
 *   SimpleForm,
 *   TextInput,
 *   FileInput,
 *   FileField,
 * } from '@/components/admin';
 *
 * const DocumentEdit = () => (
 *   <Edit>
 *     <SimpleForm>
 *       <TextInput source="title" />
 *       <FileInput source="attachments" multiple accept={{ 'image/*': [], 'application/pdf': [] }}>
 *         <FileField source="src" title="title" />
 *       </FileInput>
 *     </SimpleForm>
 *   </Edit>
 * );
 */
export const FileInput = (props: FileInputProps) => {
  const {
    alwaysOn,
    defaultValue,
    format,
    label,
    helperText,
    name: nameProp,
    onBlur: onBlurProp,
    onChange: onChangeProp,
    parse,
    resource,
    source,
    validate,
    readOnly,
    disabled,

    accept,
    maxSize,
    minSize,
    multiple = false,
    options = {},

    children,
    className,
    inputProps: inputPropsOptions,

    onRemove: onRemoveProp,
    validateFileRemoval,

    placeholder,
    labelMultiple = "ra.input.file.upload_several",
    labelSingle = "ra.input.file.upload_single",
    removeIcon,
    ...rest
  } = props;
  const { onDrop: onDropProp } = options;
  const translate = useTranslate();

  // turn a browser dropped file structure into expected structure
  const transformFile = (file: unknown) => {
    if (!(file instanceof File)) {
      return file;
    }

    const preview = URL.createObjectURL(file);
    const transformedFile: TransformedFile = {
      rawFile: file,
      src: preview,
      title: file.name,
    };

    return transformedFile;
  };

  const transformFiles = (files: unknown[]) => {
    if (!files) {
      return multiple ? [] : null;
    }

    if (Array.isArray(files)) {
      return files.map(transformFile);
    }

    return transformFile(files);
  };

  const {
    id,
    field: { onChange, onBlur, value, name },
    isRequired,
  } = useInput({
    alwaysOn,
    defaultValue,
    format: format || transformFiles,
    label,
    helperText,
    name: nameProp,
    onBlur: onBlurProp,
    onChange: onChangeProp,
    parse: parse || transformFiles,
    resource,
    source,
    validate,
    readOnly,
    disabled,
  });
  const files = value ? (Array.isArray(value) ? value : [value]) : [];
  const [isCompressing, setIsCompressing] = React.useState(false);
  const effectiveMaxSizeBytes = maxSize ?? MAX_FILE_UPLOAD_SIZE_BYTES;

  const customValidator = (file: File) => {
    if (isCompressibleImage(file)) {
      // Allow compressible image through so it can be compressed if exceeding limit
      return null;
    }
    if (isPdfFile(file)) {
      // Allow PDFs up to 50 MB through so backend compression can compress them to <= 5 MB
      if (file.size > MAX_RAW_PDF_UPLOAD_SIZE_BYTES) {
        return {
          code: "file-too-large",
          message: `PDF file exceeds the 50 MB limit.`,
        };
      }
      return null;
    }
    if (effectiveMaxSizeBytes && file.size > effectiveMaxSizeBytes) {
      return {
        code: "file-too-large",
        message: `File is larger than ${effectiveMaxSizeBytes} bytes`,
      };
    }
    return options?.validator ? options.validator(file) : null;
  };

  const onDrop = async (
    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    newFiles: any[],
    rejectedFiles: FileRejection[],
    event: DropEvent,
  ) => {
    setIsCompressing(true);
    try {
      const filesToRescue: File[] = [];
      const finalRejected: FileRejection[] = [];

      for (const rejection of rejectedFiles) {
        if (
          isPdfFile(rejection.file) &&
          rejection.file.size > MAX_RAW_PDF_UPLOAD_SIZE_BYTES
        ) {
          const sizeMb = (rejection.file.size / (1024 * 1024)).toFixed(1);
          toast.warning(
            `PDF file "${rejection.file.name}" exceeds 50 MB (${sizeMb} MB). Please upload a smaller file.`
          );
          finalRejected.push(rejection);
          continue;
        }

        const isOnlyTooLarge = rejection.errors.every(
          (err) => err.code === "file-too-large"
        );
        if (isCompressibleImage(rejection.file) && isOnlyTooLarge) {
          filesToRescue.push(rejection.file);
        } else if (
          isPdfFile(rejection.file) &&
          isOnlyTooLarge &&
          rejection.file.size <= MAX_RAW_PDF_UPLOAD_SIZE_BYTES
        ) {
          filesToRescue.push(rejection.file);
        } else {
          finalRejected.push(rejection);
        }
      }

      const acceptedNewFiles: File[] = [];
      for (const file of newFiles) {
        if (
          file instanceof File &&
          isPdfFile(file) &&
          file.size > MAX_RAW_PDF_UPLOAD_SIZE_BYTES
        ) {
          const sizeMb = (file.size / (1024 * 1024)).toFixed(1);
          toast.warning(
            `PDF file "${file.name}" exceeds 50 MB (${sizeMb} MB). Please upload a smaller file.`
          );
          finalRejected.push({
            file,
            errors: [
              {
                code: "file-too-large",
                message: `PDF file "${file.name}" exceeds 50 MB.`,
              },
            ],
          });
        } else {
          acceptedNewFiles.push(file);
        }
      }

      const processedNewFiles = await Promise.all(
        acceptedNewFiles.map(async (file) => {
          if (
            file instanceof File &&
            isCompressibleImage(file) &&
            file.size > COMPRESSED_IMAGE_MAX_SIZE_BYTES
          ) {
            return compressImageIfNeeded(file, {
              maxSizeMB: COMPRESSED_IMAGE_MAX_SIZE_MB,
            });
          }
          return file;
        })
      );

      const processedRescuedFiles = await Promise.all(
        filesToRescue.map((file) =>
          compressImageIfNeeded(file, {
            maxSizeMB: COMPRESSED_IMAGE_MAX_SIZE_MB,
          })
        )
      );

      const allAccepted = [...processedNewFiles];
      for (const file of processedRescuedFiles) {
        if (file.size <= effectiveMaxSizeBytes) {
          allAccepted.push(file);
        } else {
          finalRejected.push({
            file,
            errors: [
              {
                code: "file-too-large",
                message: `File is larger than ${effectiveMaxSizeBytes} bytes`,
              },
            ],
          });
        }
      }

      const updatedFiles = multiple ? [...files, ...allAccepted] : [...allAccepted];

      if (multiple) {
        onChange(updatedFiles);
        onBlur();
      } else {
        onChange(updatedFiles[0]);
        onBlur();
      }

      if (onDropProp) {
        onDropProp(allAccepted, finalRejected, event);
      }
    } finally {
      setIsCompressing(false);
    }
  };

  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  const onRemove = (file: any) => async () => {
    if (validateFileRemoval) {
      try {
        await validateFileRemoval(file);
      } catch {
        return;
      }
    }

    if (multiple) {
      const filteredFiles = files.filter(
        (stateFile) => !shallowEqual(stateFile, file),
      );
      onChange(filteredFiles);
      onBlur();
    } else {
      onChange(null);
      onBlur();
    }

    if (onRemoveProp) {
      onRemoveProp(file);
    }
  };

  const childrenElement =
    children && isValidElement(Children.only(children))
      ? (Children.only(children) as ReactElement)
      : undefined;

  const { getRootProps, getInputProps } = useDropzone({
    accept,
    minSize,
    multiple,
    disabled: disabled || readOnly,
    ...options,
    validator: customValidator,
    onDrop,
  });

  return (
    <FormField
      id={id}
      name={name}
      className={cn("w-full", className)}
      {...rest}
    >
      <FormLabel
        htmlFor={id}
        className={disabled || readOnly ? "cursor-default" : "cursor-pointer"}
      >
        <FieldTitle
          label={label}
          source={source}
          resource={resource}
          isRequired={isRequired}
        />
      </FormLabel>

      <div
        {...getRootProps({
          className: cn(
            "border-2 border-dashed border-muted rounded-lg p-6 text-center transition-colors",
            "hover:border-sidebar-ring focus:outline-none",
            disabled || readOnly
              ? "bg-muted cursor-not-allowed"
              : "bg-muted text-muted-foreground cursor-pointer",
          ),
        })}
      >
        <input
          id={id}
          name={name}
          {...getInputProps({
            ...inputPropsOptions,
          })}
        />

        {isCompressing ? (
          <div className="flex items-center justify-center gap-2 text-sm text-primary">
            <Loader2 className="size-4 animate-spin" />
            <span>Compressing image...</span>
          </div>
        ) : placeholder ? (
          placeholder
        ) : multiple ? (
          <p className="text-sm">{translate(labelMultiple)}</p>
        ) : (
          <p className="text-sm">{translate(labelSingle)}</p>
        )}
      </div>

      <InputHelperText helperText={helperText} />
      <FormError />

      {children && (
        <div className="previews flex flex-col gap-1">
          {
            // eslint-disable-next-line @typescript-eslint/no-explicit-any
            files.map((file: any, index: number) => (
              <FileInputPreview
                key={index}
                file={file}
                onRemove={onRemove(file)}
                removeIcon={removeIcon}
              >
                <RecordContextProvider value={file}>
                  {childrenElement}
                </RecordContextProvider>
              </FileInputPreview>
            ))
          }
        </div>
      )}
    </FormField>
  );
};

export type FileInputProps = Omit<InputProps, "type"> & {
  accept?: DropzoneOptions["accept"];
  className?: string;
  children?: ReactNode;
  labelMultiple?: string;
  labelSingle?: string;
  maxSize?: DropzoneOptions["maxSize"];
  minSize?: DropzoneOptions["minSize"];
  multiple?: DropzoneOptions["multiple"];
  options?: DropzoneOptions;
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  onRemove?: (file: any) => void;
  placeholder?: ReactNode;
  removeIcon?: ComponentType<{ className?: string }>;
  inputProps?: DropzoneInputProps & React.ComponentProps<"input">;
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  validateFileRemoval?(file: any): boolean | Promise<boolean>;
};

export interface TransformedFile {
  rawFile: File;
  src: string;
  title: string;
}

/**
 * Preview container for uploaded files in `<FileInput>`, with a remove button.
 *
 * @internal
 */
export const FileInputPreview = (props: FileInputPreviewProps) => {
  const {
    className,
    children,

    file,
    onRemove,
    removeIcon: RemoveIcon = XCircle,

    ...rest
  } = props;

  const translate = useTranslate();

  useEffect(() => {
    return () => {
      const preview = file.rawFile ? file.rawFile.preview : file.preview;

      if (preview) {
        window.URL.revokeObjectURL(preview);
      }
    };
  }, [file]);

  return (
    <div className={cn("flex flex-row gap-1", className)} {...rest}>
      <Button
        type="button"
        variant="ghost"
        size="icon"
        className="h-6 w-6 rounded-full shadow-sm cursor-pointer"
        onClick={onRemove}
        aria-label={translate("ra.action.delete")}
        title={translate("ra.action.delete")}
      >
        <RemoveIcon className="h-4 w-4" />
      </Button>
      {children}
    </div>
  );
};

export interface FileInputPreviewProps extends HTMLAttributes<HTMLDivElement> {
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  file: any;
  onRemove: () => void;
  removeIcon?: React.ComponentType<{ className?: string }>;
}
