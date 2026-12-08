'use client';

import React from 'react';
import { TextInput } from '@/components/common/input/TextInput';

export interface CreateTemplateIdentityErrors {
  name?: string;
  templateId?: string;
  fileName?: string;
}

export interface CreateTemplateIdentityFieldsProps {
  name: string;
  templateId: string;
  fileName: string;
  isSubmitting: boolean;
  isTemplateIdReadOnly?: boolean;
  errors: CreateTemplateIdentityErrors;
  onNameChange: (value: string) => void;
  onTemplateIdChange: (value: string) => void;
  onFileNameChange: (value: string) => void;
  onFileNameBlur: () => void;
}

export const CreateTemplateIdentityFields: React.FC<CreateTemplateIdentityFieldsProps> = ({
  name,
  templateId,
  fileName,
  isSubmitting,
  isTemplateIdReadOnly = false,
  errors,
  onNameChange,
  onTemplateIdChange,
  onFileNameChange,
  onFileNameBlur,
}) => (
  <>
    <TextInput
      id="tpl-name"
      label="Template Name"
      placeholder="e.g. Treasurer Profile"
      value={name}
      onChange={(e) => onNameChange(e.target.value)}
      error={errors.name}
      disabled={isSubmitting}
      autoFocus
    />

    <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
      <TextInput
        id="tpl-id"
        label="Template ID"
        placeholder="e.g. tpl_treasurer"
        value={templateId}
        onChange={(e) => onTemplateIdChange(e.target.value)}
        error={errors.templateId}
        helperText={
          isTemplateIdReadOnly
            ? 'Immutable template identifier'
            : 'Lowercase slug (a-z, 0-9, _, -)'
        }
        disabled={isSubmitting || isTemplateIdReadOnly}
      />

      <TextInput
        id="tpl-file-name"
        label="File Name (.json)"
        placeholder="e.g. Treasurer Profile.json"
        value={fileName}
        onChange={(e) => onFileNameChange(e.target.value)}
        onBlur={onFileNameBlur}
        error={errors.fileName}
        helperText="Case-preserving; .json extension enforced"
        disabled={isSubmitting}
      />
    </div>
  </>
);
