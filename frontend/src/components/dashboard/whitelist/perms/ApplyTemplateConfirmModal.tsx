'use client';

import React, { useMemo } from 'react';
import { Modal } from '@/components/common/feedback/Modal';
import { Button } from '@/components/common/input/Button';
import { Checkbox } from '@/components/common/input/Checkbox';
import { RngLoadingSpinner } from '@/components/common/feedback/RngLoadingSpinner';
import type { ApplyTemplateTargetRole } from '@/lib/model/whitelist/perms';

export interface ApplyTemplateConfirmModalProps {
  isOpen: boolean;
  templateName: string;
  targets: ApplyTemplateTargetRole[];
  selectedRoleIds: string[];
  loadingTargets?: boolean;
  isApplying?: boolean;
  onToggleRole: (roleId: string) => void;
  onConfirm: () => void;
  onClose: () => void;
}

export const ApplyTemplateConfirmModal: React.FC<ApplyTemplateConfirmModalProps> = ({
  isOpen,
  templateName,
  targets,
  selectedRoleIds,
  loadingTargets = false,
  isApplying = false,
  onToggleRole,
  onConfirm,
  onClose,
}) => {
  const selectedSet = useMemo(() => new Set(selectedRoleIds), [selectedRoleIds]);

  const footer = (
    <div className="flex items-center justify-end gap-2">
      <Button
        type="button"
        variant="ghost"
        size="sm"
        onClick={onClose}
        disabled={isApplying}
      >
        Cancel
      </Button>
      <Button
        type="button"
        variant="primary"
        size="sm"
        isLoading={isApplying}
        disabled={loadingTargets || selectedRoleIds.length === 0 || isApplying}
        onClick={onConfirm}
      >
        {`Overwrite ${selectedRoleIds.length} ${selectedRoleIds.length === 1 ? 'Role' : 'Roles'}`}
      </Button>
    </div>
  );

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      size="md"
      title={`Apply ${templateName}`}
      footer={footer}
    >
      <div className="flex flex-col gap-3">
        <p className="text-xs text-text-secondary">
          Select target roles to overwrite with this template:
        </p>

        {loadingTargets ? (
          <div className="flex items-center justify-center py-8">
            <RngLoadingSpinner size="md" label="Loading matching roles..." />
          </div>
        ) : targets.length === 0 ? (
          <p className="text-xs text-text-tertiary py-6 text-center">
            No matching roles found.
          </p>
        ) : (
          <div className="max-h-72 overflow-y-auto rounded-apple-lg border border-surface-border divide-y divide-white/[0.06]">
            {targets.map((role) => (
              <div
                key={role.roleId}
                className="flex items-center justify-between gap-3 px-3 py-2.5 hover:bg-white/[0.03]"
              >
                <Checkbox
                  id={`apply-target-${role.roleId}`}
                  checked={selectedSet.has(role.roleId)}
                  onChange={() => onToggleRole(role.roleId)}
                  label={`${role.designationName} / ${role.roleName}`}
                  disabled={isApplying}
                  className="min-w-0 flex-1"
                />
                <span className="text-xs font-mono text-zinc-400 shrink-0">
                  {role.rankCode}
                </span>
              </div>
            ))}
          </div>
        )}
      </div>
    </Modal>
  );
};
