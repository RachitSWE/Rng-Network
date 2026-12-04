'use client';

import React from 'react';
import { Trash2 } from 'lucide-react';
import { Modal } from '@/components/common/feedback/Modal';
import { Alert } from '@/components/common/feedback/Alert';
import { Badge } from '@/components/common/feedback/Badge';
import { Button } from '@/components/common/input/Button';
import type { PermissionTemplateDto } from '@/lib/model/whitelist/perms';

export interface DeleteTemplateConfirmModalProps {
  isOpen: boolean;
  template: PermissionTemplateDto | null;
  hasUnsavedChanges?: boolean;
  isDeleting?: boolean;
  deleteError?: string | null;
  onConfirm: () => Promise<void> | void;
  onClose: () => void;
}

export const DeleteTemplateConfirmModal: React.FC<DeleteTemplateConfirmModalProps> = ({
  isOpen,
  template,
  hasUnsavedChanges = false,
  isDeleting = false,
  deleteError = null,
  onConfirm,
  onClose,
}) => (
  <Modal
    isOpen={isOpen}
    onClose={() => {
      if (!isDeleting) onClose();
    }}
    title="Delete Permission Template?"
    size="sm"
  >
    <div className="flex flex-col items-center text-center gap-4">
      <div className="w-12 h-12 rounded-apple-lg bg-red-500/10 border border-red-500/20 flex items-center justify-center text-red-400">
        <Trash2 size={24} />
      </div>

      {deleteError ? (
        <Alert variant="danger" title="Could not delete template" description={deleteError} />
      ) : null}

      <div className="flex flex-col items-center gap-1.5">
        <p className="text-xs text-zinc-400 leading-relaxed">
          Delete template <strong className="text-white">{template?.name}</strong> (
          <span className="font-mono text-zinc-300">{template?.fileName}</span>)? Roles that already
          applied this template keep their saved permissions.
        </p>
        {template?.rankCode ? (
          <Badge variant="info" size="sm" className="font-mono text-[10px]">
            {template.rankCode}
          </Badge>
        ) : null}
        {hasUnsavedChanges ? (
          <p className="text-[11px] text-amber-400">
            Unsaved toggle edits in the active editor will also be discarded.
          </p>
        ) : null}
      </div>

      <div className="flex items-center justify-center gap-3 w-full pt-2">
        <Button
          type="button"
          variant="secondary"
          onClick={onClose}
          disabled={isDeleting}
          className="flex-1"
        >
          Cancel
        </Button>
        <Button
          type="button"
          variant="danger"
          isLoading={isDeleting}
          onClick={() => {
            void onConfirm();
          }}
          leftIcon={<Trash2 size={15} />}
          className="flex-1"
        >
          Delete Template
        </Button>
      </div>
    </div>
  </Modal>
);
