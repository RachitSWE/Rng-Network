'use client';

import React from 'react';
import { Sparkles } from 'lucide-react';
import { Badge } from '@/components/common/feedback/Badge';
import { Dropdown, DropdownOption } from '@/components/common/input/Dropdown';

export interface CreateTemplateRankScopeFieldProps {
  dropdownRankOptions: DropdownOption<number>[];
  effectiveMin: number;
  effectiveMax: number;
  previewRankCode: string;
  error?: string;
  isSubmitting: boolean;
  onMinRankChange: (weight: number) => void;
  onMaxRankChange: (weight: number) => void;
}

export const CreateTemplateRankScopeField: React.FC<CreateTemplateRankScopeFieldProps> = ({
  dropdownRankOptions,
  effectiveMin,
  effectiveMax,
  previewRankCode,
  error,
  isSubmitting,
  onMinRankChange,
  onMaxRankChange,
}) => (
  <div className="flex flex-col gap-2">
    <div className="flex items-center justify-between">
      <span className="text-xs font-medium text-text-secondary">Target Rank Scope</span>
      <Badge variant="info" size="sm" className="font-mono text-[10px]">
        <Sparkles size={10} className="mr-1 inline" />
        {previewRankCode}
      </Badge>
    </div>

    <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
      <Dropdown
        label="Min Rank Weight"
        size="sm"
        options={dropdownRankOptions}
        value={effectiveMin}
        onChange={onMinRankChange}
        disabled={isSubmitting || dropdownRankOptions.length === 0}
      />
      <Dropdown
        label="Max Rank Weight"
        size="sm"
        options={dropdownRankOptions}
        value={effectiveMax}
        onChange={onMaxRankChange}
        disabled={isSubmitting || dropdownRankOptions.length === 0}
      />
    </div>

    {error ? <span className="text-xs text-accent-danger">{error}</span> : null}
  </div>
);
