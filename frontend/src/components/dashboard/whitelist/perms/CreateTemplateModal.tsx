'use client';

import React, { useMemo, useState } from 'react';
import { FilePlus2, Save } from 'lucide-react';
import { Modal } from '@/components/common/feedback/Modal';
import { Alert } from '@/components/common/feedback/Alert';
import { Button } from '@/components/common/input/Button';
import type { DropdownOption } from '@/components/common/input/Dropdown';
import type {
  CreatePermissionTemplateRequest,
  PermissionTemplateDto,
  TemplateRankOption,
  UpdatePermissionTemplateMetadataRequest,
} from '@/lib/model/whitelist/perms';
import { CreateTemplateIdentityFields } from './CreateTemplateIdentityFields';
import { CreateTemplateRankScopeField } from './CreateTemplateRankScopeField';
import {
  CreateTemplateExclusionsField,
  type TemplateDesignationOption,
} from './CreateTemplateExclusionsField';

export type { TemplateDesignationOption };

export interface CreateTemplateModalProps {
  isOpen: boolean;
  initialTemplate?: PermissionTemplateDto | null;
  rankOptions: TemplateRankOption[];
  designationOptions: TemplateDesignationOption[];
  existingTemplates: PermissionTemplateDto[];
  isSubmitting?: boolean;
  submitError?: string | null;
  onClearSubmitError?: () => void;
  onSubmit: (payload: CreatePermissionTemplateRequest) => Promise<boolean>;
  onSubmitEdit?: (
    templateId: string,
    payload: UpdatePermissionTemplateMetadataRequest
  ) => Promise<boolean>;
  onClose: () => void;
}

interface FormFieldErrors {
  name?: string;
  templateId?: string;
  fileName?: string;
  rankRange?: string;
  excludedDesignations?: string;
}

const TEMPLATE_ID_PATTERN = /^[a-z0-9][a-z0-9_-]*$/;
const INVALID_FILENAME_CHARS_PATTERN = /[/\\<>:"|?*]/;
const RESERVED_TEMPLATE_IDS = new Set(['__templates__', 'targets']);
const MAX_EXCLUDED_DESIGNATIONS_LENGTH = 500;

function toSuggestedTemplateId(name: string): string {
  const slug = name
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9_-]+/g, '_')
    .replace(/^[_-]+|[_-]+$/g, '');
  if (!slug) return '';
  return `tpl_${slug}`.slice(0, 100);
}

function normalizeJsonFileName(raw: string): string {
  const trimmed = raw.trim();
  if (!trimmed) return '';
  if (trimmed.toLowerCase().endsWith('.json')) {
    return `${trimmed.slice(0, -5).trimEnd()}.json`;
  }
  return `${trimmed}.json`;
}

export const CreateTemplateModal: React.FC<CreateTemplateModalProps> = ({
  isOpen,
  initialTemplate = null,
  rankOptions,
  designationOptions,
  existingTemplates,
  isSubmitting = false,
  submitError = null,
  onClearSubmitError,
  onSubmit,
  onSubmitEdit,
  onClose,
}) => {
  const isEditMode = Boolean(initialTemplate);
  const defaultRank = rankOptions.length > 0 ? rankOptions[rankOptions.length - 1].weight : 0;

  const initialExcluded = useMemo(() => {
    const validIds = new Set(designationOptions.map((d) => d.id));
    return (initialTemplate?.excludedDesignations ?? []).filter((id) => validIds.has(id));
  }, [initialTemplate, designationOptions]);

  const [name, setName] = useState(initialTemplate?.name ?? '');
  const [templateId, setTemplateId] = useState(initialTemplate?.templateId ?? '');
  const [fileName, setFileName] = useState(initialTemplate?.fileName ?? '');
  const [idTouched, setIdTouched] = useState(Boolean(initialTemplate));
  const [fileTouched, setFileTouched] = useState(Boolean(initialTemplate));
  const [minRankWeight, setMinRankWeight] = useState<number>(
    initialTemplate?.minRankWeight ?? defaultRank
  );
  const [maxRankWeight, setMaxRankWeight] = useState<number>(
    initialTemplate?.maxRankWeight ?? defaultRank
  );
  const [excludedIds, setExcludedIds] = useState<string[]>(initialExcluded);
  const [fieldErrors, setFieldErrors] = useState<FormFieldErrors>({});

  const effectiveMin = rankOptions.some((r) => r.weight === minRankWeight) ? minRankWeight : defaultRank;
  const effectiveMax = rankOptions.some((r) => r.weight === maxRankWeight)
    ? Math.max(effectiveMin, maxRankWeight)
    : effectiveMin;

  const dropdownRankOptions: DropdownOption<number>[] = useMemo(
    () =>
      rankOptions.map((rank) => ({
        label: `${rank.code} (Weight ${rank.weight})`,
        value: rank.weight,
      })),
    [rankOptions]
  );

  const previewRankCode = useMemo(() => {
    const minCode = rankOptions.find((r) => r.weight === effectiveMin)?.code ?? `R${effectiveMin}`;
    const maxCode = rankOptions.find((r) => r.weight === effectiveMax)?.code ?? `R${effectiveMax}`;
    return effectiveMin === effectiveMax ? minCode : `${minCode}-${maxCode}`;
  }, [rankOptions, effectiveMin, effectiveMax]);

  const resetForm = () => {
    setName(initialTemplate?.name ?? '');
    setTemplateId(initialTemplate?.templateId ?? '');
    setFileName(initialTemplate?.fileName ?? '');
    setIdTouched(Boolean(initialTemplate));
    setFileTouched(Boolean(initialTemplate));
    setMinRankWeight(initialTemplate?.minRankWeight ?? defaultRank);
    setMaxRankWeight(initialTemplate?.maxRankWeight ?? defaultRank);
    setExcludedIds(initialExcluded);
    setFieldErrors({});
    onClearSubmitError?.();
  };

  const handleClose = () => {
    if (isSubmitting) return;
    resetForm();
    onClose();
  };

  const handleNameChange = (value: string) => {
    setName(value);
    if (!isEditMode && !idTouched) {
      setTemplateId(toSuggestedTemplateId(value));
    }
    if (!isEditMode && !fileTouched) {
      const trimmed = value.trim();
      setFileName(trimmed ? normalizeJsonFileName(trimmed).slice(0, 150) : '');
    }
    setFieldErrors((prev) => ({ ...prev, name: undefined }));
    onClearSubmitError?.();
  };

  const handleTemplateIdChange = (value: string) => {
    if (isEditMode) return;
    setIdTouched(true);
    setTemplateId(value.toLowerCase());
    setFieldErrors((prev) => ({ ...prev, templateId: undefined }));
    onClearSubmitError?.();
  };

  const handleFileNameChange = (value: string) => {
    setFileTouched(true);
    setFileName(value);
    setFieldErrors((prev) => ({ ...prev, fileName: undefined }));
    onClearSubmitError?.();
  };

  const handleFileNameBlur = () => {
    if (fileName.trim()) {
      setFileName(normalizeJsonFileName(fileName));
    }
  };

  const handleToggleDesignation = (desId: string) => {
    setExcludedIds((prev) =>
      prev.includes(desId) ? prev.filter((id) => id !== desId) : [...prev, desId]
    );
    setFieldErrors((prev) => ({ ...prev, excludedDesignations: undefined }));
    onClearSubmitError?.();
  };

  const handleMinRankChange = (weight: number) => {
    setMinRankWeight(weight);
    if (effectiveMax < weight) {
      setMaxRankWeight(weight);
    }
    setFieldErrors((prev) => ({ ...prev, rankRange: undefined }));
    onClearSubmitError?.();
  };

  const handleMaxRankChange = (weight: number) => {
    setMaxRankWeight(weight);
    if (weight < effectiveMin) {
      setMinRankWeight(weight);
    }
    setFieldErrors((prev) => ({ ...prev, rankRange: undefined }));
    onClearSubmitError?.();
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const trimmedName = name.trim();
    const normalizedId = (initialTemplate?.templateId ?? templateId).trim().toLowerCase();
    const normalizedFileName = normalizeJsonFileName(fileName);
    if (normalizedFileName !== fileName) {
      setFileName(normalizedFileName);
    }

    const otherTemplates = initialTemplate
      ? existingTemplates.filter(
          (t) => t.templateId.toLowerCase() !== initialTemplate.templateId.toLowerCase()
        )
      : existingTemplates;

    const errors: FormFieldErrors = {};
    if (trimmedName.length < 2 || trimmedName.length > 150) {
      errors.name = 'Template name must be between 2 and 150 characters.';
    } else if (otherTemplates.some((t) => t.name.trim().toLowerCase() === trimmedName.toLowerCase())) {
      errors.name = 'A template with this name already exists.';
    }

    if (!isEditMode) {
      if (normalizedId.length < 2 || normalizedId.length > 100) {
        errors.templateId = 'Template ID must be between 2 and 100 characters.';
      } else if (!TEMPLATE_ID_PATTERN.test(normalizedId) || RESERVED_TEMPLATE_IDS.has(normalizedId)) {
        errors.templateId = 'Use lowercase letters, numbers, underscores, or hyphens starting with alphanumeric.';
      } else if (existingTemplates.some((t) => t.templateId.toLowerCase() === normalizedId)) {
        errors.templateId = 'A template with this ID already exists.';
      }
    }

    const stem = normalizedFileName.toLowerCase().endsWith('.json')
      ? normalizedFileName.slice(0, -5).trim()
      : '';
    if (!normalizedFileName || !stem || normalizedFileName.length < 6 || normalizedFileName.length > 150) {
      errors.fileName = 'File name must have a non-empty name before .json (max 150 chars).';
    } else if (
      normalizedFileName.includes('..') ||
      INVALID_FILENAME_CHARS_PATTERN.test(normalizedFileName)
    ) {
      errors.fileName = 'File name contains invalid path characters.';
    } else if (
      otherTemplates.some((t) => t.fileName.toLowerCase() === normalizedFileName.toLowerCase())
    ) {
      errors.fileName = 'A template with this file name already exists.';
    }

    if (effectiveMin > effectiveMax) {
      errors.rankRange = 'Minimum rank weight cannot exceed maximum rank weight.';
    } else if (rankOptions.length === 0) {
      errors.rankRange = 'No rank weights available from the role hierarchy.';
    }

    if (excludedIds.join(',').length > MAX_EXCLUDED_DESIGNATIONS_LENGTH) {
      errors.excludedDesignations = 'Excluded designations list exceeds 500 characters.';
    }

    if (Object.keys(errors).length > 0) {
      setFieldErrors(errors);
      return;
    }

    const ok =
      isEditMode && initialTemplate && onSubmitEdit
        ? await onSubmitEdit(initialTemplate.templateId, {
            name: trimmedName,
            fileName: normalizedFileName,
            minRankWeight: effectiveMin,
            maxRankWeight: effectiveMax,
            excludedDesignations: excludedIds,
            version: initialTemplate.version,
          })
        : await onSubmit({
            templateId: normalizedId,
            name: trimmedName,
            fileName: normalizedFileName,
            minRankWeight: effectiveMin,
            maxRankWeight: effectiveMax,
            excludedDesignations: excludedIds,
          });
    if (ok && !isEditMode) {
      resetForm();
    }
  };

  const footer = (
    <>
      <Button
        type="button"
        variant="ghost"
        size="md"
        onClick={handleClose}
        disabled={isSubmitting}
      >
        Cancel
      </Button>
      <Button
        type="submit"
        form="create-permission-template-form"
        variant="primary"
        size="md"
        isLoading={isSubmitting}
        leftIcon={isEditMode ? <Save size={15} /> : <FilePlus2 size={15} />}
      >
        {isEditMode ? 'Save Metadata' : 'Create & Configure'}
      </Button>
    </>
  );

  return (
    <Modal
      isOpen={isOpen}
      onClose={handleClose}
      size="lg"
      title={isEditMode ? 'Edit Permission Template' : 'Create Permission Template'}
      description={
        isEditMode
          ? 'Update template display details, rank bounds, and excluded designations without modifying saved toggles.'
          : 'Create a rank-scoped permission preset initialized with all permissions disabled, then configure toggles directly.'
      }
      footer={footer}
    >
      <form
        id="create-permission-template-form"
        onSubmit={(e) => { void handleSubmit(e); }}
        className="flex flex-col gap-4"
      >
        {submitError ? (
          <Alert
            variant="danger"
            title={isEditMode ? 'Could not update template' : 'Could not create template'}
            description={submitError}
          />
        ) : null}

        <CreateTemplateIdentityFields
          name={name}
          templateId={templateId}
          fileName={fileName}
          isSubmitting={isSubmitting}
          isTemplateIdReadOnly={isEditMode}
          errors={fieldErrors}
          onNameChange={handleNameChange}
          onTemplateIdChange={handleTemplateIdChange}
          onFileNameChange={handleFileNameChange}
          onFileNameBlur={handleFileNameBlur}
        />

        <CreateTemplateRankScopeField
          dropdownRankOptions={dropdownRankOptions}
          effectiveMin={effectiveMin}
          effectiveMax={effectiveMax}
          previewRankCode={previewRankCode}
          error={fieldErrors.rankRange}
          isSubmitting={isSubmitting}
          onMinRankChange={handleMinRankChange}
          onMaxRankChange={handleMaxRankChange}
        />

        <CreateTemplateExclusionsField
          designationOptions={designationOptions}
          excludedIds={excludedIds}
          error={fieldErrors.excludedDesignations}
          isSubmitting={isSubmitting}
          onToggleDesignation={handleToggleDesignation}
        />
      </form>
    </Modal>
  );
};
