'use client';

import React from 'react';
import { Checkbox } from '@/components/common/input/Checkbox';

export interface TemplateDesignationOption {
  id: string;
  name: string;
}

export interface CreateTemplateExclusionsFieldProps {
  designationOptions: TemplateDesignationOption[];
  excludedIds: string[];
  error?: string;
  isSubmitting: boolean;
  onToggleDesignation: (designationId: string) => void;
}

export const CreateTemplateExclusionsField: React.FC<CreateTemplateExclusionsFieldProps> = ({
  designationOptions,
  excludedIds,
  error,
  isSubmitting,
  onToggleDesignation,
}) => (
  <div className="flex flex-col gap-2">
    <div className="flex items-center justify-between">
      <span className="text-xs font-medium text-text-secondary">
        Excluded Designations (Optional)
      </span>
      <span className="text-[11px] font-mono text-zinc-400">
        {excludedIds.length} excluded
      </span>
    </div>

    {designationOptions.length === 0 ? (
      <p className="text-xs text-text-tertiary">No designations loaded.</p>
    ) : (
      <div className="max-h-40 overflow-y-auto rounded-apple-lg border border-surface-border divide-y divide-white/[0.06] bg-white/[0.01]">
        {designationOptions.map((des) => (
          <div key={des.id} className="px-3 py-2 hover:bg-white/[0.03]">
            <Checkbox
              id={`exclude-des-${des.id}`}
              checked={excludedIds.includes(des.id)}
              onChange={() => onToggleDesignation(des.id)}
              label={des.name}
              disabled={isSubmitting}
            />
          </div>
        ))}
      </div>
    )}

    {error ? <span className="text-xs text-accent-danger">{error}</span> : null}
  </div>
);
