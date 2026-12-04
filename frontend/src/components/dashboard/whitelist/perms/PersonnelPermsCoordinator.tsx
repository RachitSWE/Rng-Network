'use client';

import React, { useState, useEffect, useMemo, useCallback } from 'react';
import { useToast } from '@/components/common/feedback/ToastProvider';
import { RngLoadingSpinner } from '@/components/common/feedback/RngLoadingSpinner';
import { GlobalUnsavedChangesBar } from '@/components/dashboard/layout/GlobalUnsavedChangesBar';
import { getStoredAccessToken } from '@/lib/api/core/client';
import {
  applyPermissionTemplate,
  createPermissionTemplate,
  deletePermissionTemplate,
  fetchPermissionTemplates,
  fetchPermsExplorer,
  fetchTemplateApplyTargets,
  updatePermissionTemplate,
  updatePermissionTemplateMetadata,
  updateRolePermissions,
} from '@/lib/api/dashboard/whitelist/perms';
import { PermsBreadcrumbBar } from './PermsBreadcrumbBar';
import { PermsFolderList } from './PermsFolderList';
import { PermsFileList } from './PermsFileList';
import { PermsEditorDeck } from './PermsEditorDeck';
import { ApplyTemplateConfirmModal } from './ApplyTemplateConfirmModal';
import { DeleteTemplateConfirmModal } from './DeleteTemplateConfirmModal';
import {
  CreateTemplateModal,
  type TemplateDesignationOption,
} from './CreateTemplateModal';
import {
  cascadePermissionToggle,
  parseValidatedPermsSchema,
} from './permsHierarchySanitizer';
import type {
  ApplyTemplateTargetRole,
  CreatePermissionTemplateRequest,
  PermissionTemplateDto,
  PermsFolderNode,
  PermsFileNode,
  PermsRoleSchema,
  PermsEditorTab,
  PermsServerSummary,
  ExplorerView,
  TemplateRankOption,
  UpdatePermissionTemplateMetadataRequest,
} from '@/lib/model/whitelist/perms';

const TEMPLATES_FOLDER_ID = '__templates__';

function templateToFileNode(tpl: PermissionTemplateDto): PermsFileNode {
  return {
    id: tpl.templateId,
    name: tpl.name,
    fileName: tpl.fileName,
    designationId: TEMPLATES_FOLDER_ID,
    designationName: 'Templates',
    rankWeight: tpl.maxRankWeight,
    rankCode: tpl.rankCode,
    fileKind: 'template',
    templateId: tpl.templateId,
    schema: {
      title: '(Permission Template)',
      metadata: {
        role_name: tpl.name,
        designation_id: TEMPLATES_FOLDER_ID,
        designation_name: 'Templates',
        code: tpl.rankCode,
        weight: tpl.maxRankWeight,
        version: tpl.version,
        last_modified_at: tpl.updatedAt ?? undefined,
        last_modified_by: tpl.updatedBy ?? undefined,
      },
      permissions: tpl.permissions,
    },
  };
}

function buildTemplatesFolder(templates: PermissionTemplateDto[]): PermsFolderNode {
  return {
    id: TEMPLATES_FOLDER_ID,
    name: 'Templates',
    files: templates.map(templateToFileNode),
  };
}

export const PersonnelPermsCoordinator: React.FC = () => {
  const { toast } = useToast();
  const [loading, setLoading] = useState(true);
  const [folders, setFolders] = useState<PermsFolderNode[]>([]);
  const [templates, setTemplates] = useState<PermissionTemplateDto[]>([]);
  const [explorerRanks, setExplorerRanks] = useState<TemplateRankOption[]>([]);
  const [servers, setServers] = useState<PermsServerSummary[]>([]);
  const [labels, setLabels] = useState<Record<string, string>>({});
  const [view, setView] = useState<ExplorerView>({ type: 'root' });
  const [searchQuery, setSearchQuery] = useState('');
  const [activeTab, setActiveTab] = useState<PermsEditorTab>('visual');
  const [copied, setCopied] = useState(false);
  const [jsonText, setJsonText] = useState<string>('');
  const [baselineJson, setBaselineJson] = useState<string>('');
  const [selectedTemplateId, setSelectedTemplateId] = useState<string | undefined>(undefined);
  const [isSaving, setIsSaving] = useState(false);
  const [applyModalOpen, setApplyModalOpen] = useState(false);
  const [loadingApplyTargets, setLoadingApplyTargets] = useState(false);
  const [isApplyingTemplate, setIsApplyingTemplate] = useState(false);
  const [applyTargets, setApplyTargets] = useState<ApplyTemplateTargetRole[]>([]);
  const [selectedApplyRoleIds, setSelectedApplyRoleIds] = useState<string[]>([]);
  const [createModalOpen, setCreateModalOpen] = useState(false);
  const [editingTemplate, setEditingTemplate] = useState<PermissionTemplateDto | null>(null);
  const [isCreatingTemplate, setIsCreatingTemplate] = useState(false);
  const [createTemplateError, setCreateTemplateError] = useState<string | null>(null);
  const [deletingTemplate, setDeletingTemplate] = useState<PermissionTemplateDto | null>(null);
  const [isDeletingTemplate, setIsDeletingTemplate] = useState(false);
  const [deleteTemplateError, setDeleteTemplateError] = useState<string | null>(null);

  useEffect(() => {
    let isMounted = true;
    void (async () => {
      try {
        const token = getStoredAccessToken() || undefined;
        const [res, templatesRes] = await Promise.all([
          fetchPermsExplorer(token),
          Promise.resolve(fetchPermissionTemplates(token)).catch(() => null),
        ]);
        if (!isMounted) return;

        const loadedTemplates =
          templatesRes?.success && Array.isArray(templatesRes.data) ? templatesRes.data : [];
        setTemplates(loadedTemplates);

        const mergedLabels: Record<string, string> = {};
        for (const tpl of loadedTemplates) {
          if (tpl.labels) Object.assign(mergedLabels, tpl.labels);
        }

        if (res?.success && res.data) {
          const designationFolders = res.data.folders || [];
          setFolders([buildTemplatesFolder(loadedTemplates), ...designationFolders]);
          setExplorerRanks(Array.isArray(res.data.ranks) ? res.data.ranks : []);
          setServers(res.data.servers || []);
          setLabels({ ...mergedLabels, ...(res.data.labels || {}) });
        }
      } catch (err: unknown) {
        if (isMounted) {
          toast({
            type: 'error',
            title: 'Failed to Synchronize Permissions Directory',
            description: err instanceof Error ? err.message : 'Error loading role permissions.',
          });
        }
      } finally {
        if (isMounted) setLoading(false);
      }
    })();
    return () => { isMounted = false; };
  }, [toast]);

  const activeFolder = useMemo(() => {
    if (view.type === 'folder' || view.type === 'file') {
      return folders.find((f) => f.id === view.folderId) || null;
    }
    return null;
  }, [folders, view]);

  const activeFile = useMemo(() => {
    if (view.type === 'file' && activeFolder) {
      return activeFolder.files.find((f) => f.id === view.fileId) || null;
    }
    return null;
  }, [activeFolder, view]);

  const normalizedQuery = searchQuery.trim().toLowerCase();
  const fileMatches = useCallback(
    (f: PermsFileNode) =>
      !normalizedQuery ||
      f.name.toLowerCase().includes(normalizedQuery) ||
      f.fileName.toLowerCase().includes(normalizedQuery) ||
      f.rankCode.toLowerCase().includes(normalizedQuery),
    [normalizedQuery]
  );

  const filteredFolders = useMemo(() => {
    if (!normalizedQuery) return folders;
    return folders
      .map((f) => {
        if (f.name.toLowerCase().includes(normalizedQuery)) return f;
        const matching = f.files.filter(fileMatches);
        return matching.length > 0 ? { ...f, files: matching } : null;
      })
      .filter((f): f is PermsFolderNode => f !== null);
  }, [folders, normalizedQuery, fileMatches]);

  const filteredActiveFolder = useMemo(() => {
    if (!activeFolder || !normalizedQuery) return activeFolder;
    return { ...activeFolder, files: activeFolder.files.filter(fileMatches) };
  }, [activeFolder, normalizedQuery, fileMatches]);

  const handleCopyJson = async () => {
    try {
      await navigator.clipboard.writeText(jsonText);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    } catch {}
  };

  const handleUpdateFileSchema = (fileId: string, updatedSchema: PermsRoleSchema) => {
    setFolders((prev) =>
      prev.map((f) => ({
        ...f,
        files: f.files.map((file) => (file.id === fileId ? { ...file, schema: updatedSchema } : file)),
      }))
    );
  };

  const handleTogglePermission = (path: string[], enabled: boolean) => {
    if (!activeFile) return;
    setSelectedTemplateId(undefined);
    const nextSchema: PermsRoleSchema = {
      ...activeFile.schema,
      permissions: cascadePermissionToggle(activeFile.schema.permissions, path, enabled),
    };
    setJsonText(JSON.stringify(nextSchema, null, 2));
    handleUpdateFileSchema(activeFile.id, nextSchema);
  };

  const handleJsonChange = (text: string) => {
    setSelectedTemplateId(undefined);
    setJsonText(text);
    if (!activeFile) return;
    const parsed = parseValidatedPermsSchema(text);
    if (parsed) handleUpdateFileSchema(activeFile.id, parsed);
  };

  const isDirty = view.type === 'file' && Boolean(activeFile) && jsonText !== baselineJson;

  const handleReset = useCallback(() => {
    if (!activeFile) return;
    setSelectedTemplateId(undefined);
    setJsonText(baselineJson);
    const parsed = parseValidatedPermsSchema(baselineJson);
    if (parsed) handleUpdateFileSchema(activeFile.id, parsed);
  }, [activeFile, baselineJson]);

  const handleSelectTemplateForRole = useCallback((templateId: string) => {
    if (!activeFile || activeFile.fileKind === 'template') return;
    const tpl = templates.find((item) => item.templateId === templateId);
    if (!tpl) return;

    const clonedPerms = JSON.parse(JSON.stringify(tpl.permissions)) as PermsRoleSchema['permissions'];
    const nextSchema: PermsRoleSchema = {
      ...activeFile.schema,
      permissions: clonedPerms,
    };
    setSelectedTemplateId(templateId);
    setJsonText(JSON.stringify(nextSchema, null, 2));
    handleUpdateFileSchema(activeFile.id, nextSchema);
  }, [activeFile, templates]);

  const handleOpenApplyModal = useCallback(async () => {
    if (!activeFile || activeFile.fileKind !== 'template') return;
    const tplId = activeFile.templateId || activeFile.id;
    setApplyModalOpen(true);
    setLoadingApplyTargets(true);
    setApplyTargets([]);
    setSelectedApplyRoleIds([]);

    try {
      const token = getStoredAccessToken() || undefined;
      const res = await fetchTemplateApplyTargets(tplId, token);
      if (res?.success && Array.isArray(res.data)) {
        setApplyTargets(res.data);
        setSelectedApplyRoleIds(res.data.map((role) => role.roleId));
      }
    } catch (err: unknown) {
      toast({
        type: 'error',
        title: 'Failed to Load Matching Roles',
        description: err instanceof Error ? err.message : 'Unable to resolve target roles.',
      });
      setApplyModalOpen(false);
    } finally {
      setLoadingApplyTargets(false);
    }
  }, [activeFile, toast]);

  const handleToggleApplyRole = useCallback((roleId: string) => {
    setSelectedApplyRoleIds((prev) =>
      prev.includes(roleId) ? prev.filter((id) => id !== roleId) : [...prev, roleId]
    );
  }, []);

  const handleConfirmApplyTemplate = useCallback(async () => {
    if (!activeFile || activeFile.fileKind !== 'template' || selectedApplyRoleIds.length === 0) {
      return;
    }
    const tplId = activeFile.templateId || activeFile.id;
    setIsApplyingTemplate(true);
    try {
      const token = getStoredAccessToken() || undefined;
      const res = await applyPermissionTemplate(tplId, selectedApplyRoleIds, token);
      if (res?.success && res.data) {
        const explorerRes = await fetchPermsExplorer(token).catch(() => null);
        if (explorerRes?.success && explorerRes.data) {
          const designationFolders = explorerRes.data.folders || [];
          setFolders((prev) => {
            const tplFolder = prev.find((f) => f.id === TEMPLATES_FOLDER_ID);
            return tplFolder ? [tplFolder, ...designationFolders] : designationFolders;
          });
          if (explorerRes.data.labels) {
            setLabels((prev) => ({ ...prev, ...explorerRes.data!.labels }));
          }
        }
        window.dispatchEvent(new CustomEvent('rng:permissions-updated'));
        toast({
          type: 'success',
          title: 'Template Applied',
          description: `Overwrote permissions for ${res.data.updatedCount} matching ${res.data.updatedCount === 1 ? 'role' : 'roles'}.`,
        });
        setApplyModalOpen(false);
      }
    } catch (err: unknown) {
      toast({
        type: 'error',
        title: 'Failed to Apply Template',
        description: err instanceof Error ? err.message : 'Unable to apply template across roles.',
      });
    } finally {
      setIsApplyingTemplate(false);
    }
  }, [activeFile, selectedApplyRoleIds, toast]);

  const handleCreateTemplate = useCallback(async (
    payload: CreatePermissionTemplateRequest
  ): Promise<boolean> => {
    setIsCreatingTemplate(true);
    setCreateTemplateError(null);
    try {
      const token = getStoredAccessToken() || undefined;
      const res = await createPermissionTemplate(payload, token);
      if (res?.success && res.data) {
        const createdTpl = res.data;
        const nextTemplates = [...templates, createdTpl];
        setTemplates(nextTemplates);
        setFolders((prev) => {
          const designationFolders = prev.filter((f) => f.id !== TEMPLATES_FOLDER_ID);
          return [buildTemplatesFolder(nextTemplates), ...designationFolders];
        });
        if (createdTpl.labels) {
          setLabels((prev) => ({ ...prev, ...createdTpl.labels }));
        }
        const createdFile = templateToFileNode(createdTpl);
        const text = JSON.stringify(createdFile.schema, null, 2);
        setSelectedTemplateId(undefined);
        setJsonText(text);
        setBaselineJson(text);
        setSearchQuery('');
        setActiveTab('visual');
        setCreateModalOpen(false);
        setView({ type: 'file', folderId: TEMPLATES_FOLDER_ID, fileId: createdTpl.templateId });
        toast({
          type: 'success',
          title: 'Template Created',
          description: `Created ${createdTpl.name} (${createdTpl.rankCode}) with all permissions disabled.`,
        });
        return true;
      }
      setCreateTemplateError('Unexpected response while creating permission template.');
      return false;
    } catch (err: unknown) {
      setCreateTemplateError(
        err instanceof Error ? err.message : 'Unable to create permission template.'
      );
      return false;
    } finally {
      setIsCreatingTemplate(false);
    }
  }, [templates, toast]);

  const handleUpdateTemplateMetadata = useCallback(async (
    templateId: string,
    payload: UpdatePermissionTemplateMetadataRequest
  ): Promise<boolean> => {
    setIsCreatingTemplate(true);
    setCreateTemplateError(null);
    try {
      const token = getStoredAccessToken() || undefined;
      const res = await updatePermissionTemplateMetadata(templateId, payload, token);
      if (res?.success && res.data) {
        const updatedTpl = res.data;
        const nextTemplates = templates.map((t) =>
          t.templateId === updatedTpl.templateId ? updatedTpl : t
        );
        setTemplates(nextTemplates);

        const openFileIsTarget =
          view.type === 'file' &&
          view.folderId === TEMPLATES_FOLDER_ID &&
          activeFile?.id === updatedTpl.templateId;

        if (openFileIsTarget && activeFile) {
          const updatedMeta = {
            ...activeFile.schema.metadata,
            role_name: updatedTpl.name,
            code: updatedTpl.rankCode,
            weight: updatedTpl.maxRankWeight,
            version: updatedTpl.version,
            last_modified_at: updatedTpl.updatedAt ?? activeFile.schema.metadata.last_modified_at,
            last_modified_by: updatedTpl.updatedBy ?? activeFile.schema.metadata.last_modified_by,
          };
          const currentParsed = parseValidatedPermsSchema(jsonText) ?? activeFile.schema;
          const nextDraftSchema: PermsRoleSchema = {
            ...currentParsed,
            metadata: updatedMeta,
          };
          const baselineParsed = parseValidatedPermsSchema(baselineJson) ?? {
            ...activeFile.schema,
            permissions: updatedTpl.permissions,
          };
          const nextBaselineSchema: PermsRoleSchema = {
            ...baselineParsed,
            metadata: updatedMeta,
          };
          const updatedFileNode: PermsFileNode = {
            ...templateToFileNode(updatedTpl),
            schema: nextDraftSchema,
          };
          setFolders((prev) =>
            prev.map((f) => {
              if (f.id !== TEMPLATES_FOLDER_ID) return f;
              return {
                ...f,
                files: f.files.map((file) =>
                  file.id === updatedTpl.templateId ? updatedFileNode : file
                ),
              };
            })
          );
          setJsonText(JSON.stringify(nextDraftSchema, null, 2));
          setBaselineJson(JSON.stringify(nextBaselineSchema, null, 2));
        } else {
          setFolders((prev) => {
            const designationFolders = prev.filter((f) => f.id !== TEMPLATES_FOLDER_ID);
            return [buildTemplatesFolder(nextTemplates), ...designationFolders];
          });
        }

        if (updatedTpl.labels) {
          setLabels((prev) => ({ ...prev, ...updatedTpl.labels }));
        }
        setEditingTemplate(null);
        toast({
          type: 'success',
          title: 'Template Metadata Updated',
          description: `Updated ${updatedTpl.name} (${updatedTpl.rankCode}, v${updatedTpl.version}).`,
        });
        return true;
      }
      setCreateTemplateError('Unexpected response while updating permission template.');
      return false;
    } catch (err: unknown) {
      setCreateTemplateError(
        err instanceof Error ? err.message : 'Unable to update permission template.'
      );
      return false;
    } finally {
      setIsCreatingTemplate(false);
    }
  }, [activeFile, baselineJson, jsonText, templates, toast, view]);

  const handleConfirmDeleteTemplate = useCallback(async () => {
    if (!deletingTemplate) return;
    setIsDeletingTemplate(true);
    setDeleteTemplateError(null);
    try {
      const token = getStoredAccessToken() || undefined;
      const res = await deletePermissionTemplate(
        deletingTemplate.templateId,
        deletingTemplate.version,
        token
      );
      if (res?.success) {
        const deletedId = deletingTemplate.templateId;
        const deletedName = deletingTemplate.name;
        const nextTemplates = templates.filter((t) => t.templateId !== deletedId);
        setTemplates(nextTemplates);
        setFolders((prev) => {
          const designationFolders = prev.filter((f) => f.id !== TEMPLATES_FOLDER_ID);
          return [buildTemplatesFolder(nextTemplates), ...designationFolders];
        });

        const openFileDeleted =
          view.type === 'file' &&
          view.folderId === TEMPLATES_FOLDER_ID &&
          view.fileId === deletedId;
        if (openFileDeleted) {
          setSelectedTemplateId(undefined);
          setJsonText('');
          setBaselineJson('');
          setSearchQuery('');
          setView({ type: 'folder', folderId: TEMPLATES_FOLDER_ID });
        }

        setDeletingTemplate(null);
        toast({
          type: 'info',
          title: 'Template Deleted',
          description: `Deleted ${deletedName} (${deletedId}).`,
        });
      }
    } catch (err: unknown) {
      setDeleteTemplateError(
        err instanceof Error ? err.message : 'Unable to delete permission template.'
      );
    } finally {
      setIsDeletingTemplate(false);
    }
  }, [deletingTemplate, templates, toast, view]);

  const handleSave = useCallback(async () => {
    if (!activeFile) return;
    const validatedSchema = parseValidatedPermsSchema(jsonText);
    if (!validatedSchema) {
      toast({
        type: 'error',
        title: 'Invalid JSON Schema',
        description: 'Fix JSON syntax and ensure permissions is an object before saving.',
      });
      return;
    }
    setIsSaving(true);
    try {
      const token = getStoredAccessToken() || undefined;
      if (activeFile.fileKind === 'template') {
        const tplId = activeFile.templateId || activeFile.id;
        const res = await updatePermissionTemplate(
          tplId,
          validatedSchema.permissions,
          validatedSchema.metadata.version,
          token
        );
        if (res?.success && res.data) {
          const updatedTpl = res.data;
          const syncedSchema: PermsRoleSchema = {
            ...validatedSchema,
            metadata: {
              ...validatedSchema.metadata,
              version: updatedTpl.version,
              last_modified_at: updatedTpl.updatedAt ?? validatedSchema.metadata.last_modified_at,
              last_modified_by: updatedTpl.updatedBy ?? validatedSchema.metadata.last_modified_by,
            },
            permissions: updatedTpl.permissions || validatedSchema.permissions,
          };
          const syncedText = JSON.stringify(syncedSchema, null, 2);
          handleUpdateFileSchema(activeFile.id, syncedSchema);
          setTemplates((prev) => prev.map((t) => (t.templateId === updatedTpl.templateId ? updatedTpl : t)));
          setJsonText(syncedText);
          setBaselineJson(syncedText);
          if (updatedTpl.labels) {
            setLabels((prev) => ({ ...prev, ...updatedTpl.labels }));
          }
          toast({
            type: 'success',
            title: 'Template Saved',
            description: `Updated ${activeFile.name} (v${updatedTpl.version}).`,
          });
        }
        return;
      }

      const res = await updateRolePermissions(
        activeFile.id,
        validatedSchema.permissions,
        validatedSchema.metadata.version,
        token
      );
      if (res?.success && res.data) {
        const syncedSchema: PermsRoleSchema = {
          ...validatedSchema,
          metadata: {
            ...validatedSchema.metadata,
            version: res.data.version,
            last_modified_at: res.data.updatedAt ?? validatedSchema.metadata.last_modified_at,
            last_modified_by: res.data.updatedBy ?? validatedSchema.metadata.last_modified_by,
          },
          permissions: res.data.permissions || validatedSchema.permissions,
        };
        const syncedText = JSON.stringify(syncedSchema, null, 2);
        handleUpdateFileSchema(activeFile.id, syncedSchema);
        setJsonText(syncedText);
        setBaselineJson(syncedText);
        setSelectedTemplateId(undefined);
        if (res.data.labels) {
          setLabels((prev) => ({ ...prev, ...res.data.labels }));
        }
        window.dispatchEvent(new CustomEvent('rng:permissions-updated'));
        toast({
          type: 'success',
          title: 'Permissions Saved',
          description: `Updated policy for ${activeFile.name} (v${res.data.version}).`,
        });
      }
    } catch (err: unknown) {
      toast({
        type: 'error',
        title: 'Failed to Save Permissions',
        description: err instanceof Error ? err.message : 'Unable to persist role permissions.',
      });
    } finally {
      setIsSaving(false);
    }
  }, [activeFile, jsonText, toast]);

  useEffect(() => {
    const handleBeforeUnload = (e: BeforeUnloadEvent) => {
      if (isDirty) {
        e.preventDefault();
        e.returnValue = '';
      }
    };
    window.addEventListener('beforeunload', handleBeforeUnload);
    return () => window.removeEventListener('beforeunload', handleBeforeUnload);
  }, [isDirty]);

  const templateOptions = useMemo(
    () =>
      templates.map((tpl) => ({
        label: `${tpl.name} (${tpl.rankCode})`,
        value: tpl.templateId,
      })),
    [templates]
  );

  const designationOptions: TemplateDesignationOption[] = useMemo(
    () =>
      folders
        .filter((f) => f.id !== TEMPLATES_FOLDER_ID)
        .map((f) => ({ id: f.id, name: f.name })),
    [folders]
  );

  const rankOptions: TemplateRankOption[] = useMemo(() => {
    if (explorerRanks.length > 0) {
      return [...explorerRanks].sort((a, b) => b.weight - a.weight);
    }
    const seen = new Map<number, string>();
    for (const folder of folders) {
      if (folder.id === TEMPLATES_FOLDER_ID) continue;
      for (const file of folder.files) {
        if (!seen.has(file.rankWeight)) {
          seen.set(file.rankWeight, file.rankCode);
        }
      }
    }
    return Array.from(seen.entries())
      .map(([weight, code]) => ({ weight, code }))
      .sort((a, b) => b.weight - a.weight);
  }, [explorerRanks, folders]);

  if (loading) {
    return (
      <div className="flex flex-col items-center justify-center min-h-[380px] gap-3">
        <RngLoadingSpinner size="lg" label="Synchronizing Role Hierarchy..." />
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-4 w-full pb-32">
      <PermsBreadcrumbBar
        view={view}
        activeFolder={activeFolder}
        activeFile={activeFile}
        searchQuery={searchQuery}
        onSearchChange={setSearchQuery}
        onNavigateRoot={() => { if (isDirty) handleReset(); setSelectedTemplateId(undefined); setSearchQuery(''); setView({ type: 'root' }); }}
        onNavigateFolder={(folderId) => { if (isDirty) handleReset(); setSelectedTemplateId(undefined); setSearchQuery(''); setView({ type: 'folder', folderId }); }}
        onNavigateBack={() => {
          setSearchQuery('');
          setSelectedTemplateId(undefined);
          if (view.type === 'file') {
            if (isDirty) handleReset();
            setView({ type: 'folder', folderId: view.folderId });
          } else if (view.type === 'folder') {
            setView({ type: 'root' });
          }
        }}
        activeTab={activeTab}
        onTabChange={setActiveTab}
        onCopyJson={handleCopyJson}
        copied={copied}
        isDirty={isDirty}
        templateOptions={templateOptions}
        selectedTemplateId={selectedTemplateId}
        onSelectTemplateForRole={handleSelectTemplateForRole}
        onOpenApplyTemplate={() => { void handleOpenApplyModal(); }}
        canCreateTemplate={
          view.type === 'folder' &&
          activeFolder?.id === TEMPLATES_FOLDER_ID &&
          activeFolder.files.length > 0
        }
        onOpenCreateTemplate={() => {
          setEditingTemplate(null);
          setCreateTemplateError(null);
          setCreateModalOpen(true);
        }}
        onOpenEditTemplate={
          activeFile?.fileKind === 'template'
            ? () => {
                const tpl = templates.find(
                  (t) => t.templateId === (activeFile.templateId || activeFile.id)
                );
                if (tpl) {
                  setCreateModalOpen(false);
                  setCreateTemplateError(null);
                  setEditingTemplate(tpl);
                }
              }
            : undefined
        }
        onOpenDeleteTemplate={
          activeFile?.fileKind === 'template'
            ? () => {
                const tpl = templates.find(
                  (t) => t.templateId === (activeFile.templateId || activeFile.id)
                );
                if (tpl) {
                  setDeleteTemplateError(null);
                  setDeletingTemplate(tpl);
                }
              }
            : undefined
        }
      />

      {view.type === 'root' && (
        <PermsFolderList
          folders={filteredFolders}
          onSelectFolder={(folderId) => { setSearchQuery(''); setView({ type: 'folder', folderId }); }}
        />
      )}

      {view.type === 'folder' && filteredActiveFolder && (
        <PermsFileList
          folder={filteredActiveFolder}
          onSelectFile={(file) => {
            const text = JSON.stringify(file.schema, null, 2);
            setSelectedTemplateId(undefined);
            setJsonText(text);
            setBaselineJson(text);
            setSearchQuery('');
            setView({ type: 'file', folderId: file.designationId, fileId: file.id });
          }}
          onOpenCreateTemplate={
            filteredActiveFolder.id === TEMPLATES_FOLDER_ID && (activeFolder?.files.length ?? 0) === 0
              ? () => {
                  setEditingTemplate(null);
                  setCreateTemplateError(null);
                  setCreateModalOpen(true);
                }
              : undefined
          }
          onEditTemplate={
            filteredActiveFolder.id === TEMPLATES_FOLDER_ID
              ? (file) => {
                  const tpl = templates.find(
                    (t) => t.templateId === (file.templateId || file.id)
                  );
                  if (tpl) {
                    setCreateModalOpen(false);
                    setCreateTemplateError(null);
                    setEditingTemplate(tpl);
                  }
                }
              : undefined
          }
          onDeleteTemplate={
            filteredActiveFolder.id === TEMPLATES_FOLDER_ID
              ? (file) => {
                  const tpl = templates.find(
                    (t) => t.templateId === (file.templateId || file.id)
                  );
                  if (tpl) {
                    setDeleteTemplateError(null);
                    setDeletingTemplate(tpl);
                  }
                }
              : undefined
          }
        />
      )}

      {view.type === 'file' && activeFile && (
        <PermsEditorDeck
          selectedFile={activeFile}
          activeTab={activeTab}
          jsonText={jsonText}
          onJsonChange={handleJsonChange}
          onTogglePermission={handleTogglePermission}
          searchQuery={searchQuery}
          servers={servers}
          labels={labels}
        />
      )}

      <CreateTemplateModal
        key={editingTemplate?.templateId ?? 'create'}
        isOpen={createModalOpen || editingTemplate !== null}
        initialTemplate={editingTemplate}
        rankOptions={rankOptions}
        designationOptions={designationOptions}
        existingTemplates={templates}
        isSubmitting={isCreatingTemplate}
        submitError={createTemplateError}
        onClearSubmitError={() => setCreateTemplateError(null)}
        onSubmit={handleCreateTemplate}
        onSubmitEdit={handleUpdateTemplateMetadata}
        onClose={() => {
          if (!isCreatingTemplate) {
            setCreateTemplateError(null);
            setCreateModalOpen(false);
            setEditingTemplate(null);
          }
        }}
      />

      <DeleteTemplateConfirmModal
        isOpen={deletingTemplate !== null}
        template={deletingTemplate}
        hasUnsavedChanges={
          isDirty &&
          Boolean(
            deletingTemplate &&
              activeFile?.id === deletingTemplate.templateId
          )
        }
        isDeleting={isDeletingTemplate}
        deleteError={deleteTemplateError}
        onConfirm={handleConfirmDeleteTemplate}
        onClose={() => {
          if (!isDeletingTemplate) {
            setDeleteTemplateError(null);
            setDeletingTemplate(null);
          }
        }}
      />

      <ApplyTemplateConfirmModal
        isOpen={applyModalOpen}
        templateName={activeFile?.name || 'Template'}
        targets={applyTargets}
        selectedRoleIds={selectedApplyRoleIds}
        loadingTargets={loadingApplyTargets}
        isApplying={isApplyingTemplate}
        onToggleRole={handleToggleApplyRole}
        onConfirm={() => { void handleConfirmApplyTemplate(); }}
        onClose={() => { if (!isApplyingTemplate) setApplyModalOpen(false); }}
      />

      <GlobalUnsavedChangesBar
        isDirty={isDirty}
        isSaving={isSaving}
        onSave={handleSave}
        onReset={handleReset}
        message="Careful — you have unsaved policy edits!"
      />
    </div>
  );
};
