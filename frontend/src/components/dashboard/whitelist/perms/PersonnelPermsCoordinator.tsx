'use client';

import React, { useState, useEffect, useMemo, useCallback } from 'react';
import { useToast } from '@/components/common/feedback/ToastProvider';
import { RngLoadingSpinner } from '@/components/common/feedback/RngLoadingSpinner';
import { GlobalUnsavedChangesBar } from '@/components/dashboard/layout/GlobalUnsavedChangesBar';
import { getStoredAccessToken } from '@/lib/api/core/client';
import {
  applyPermissionTemplate,
  fetchPermissionTemplates,
  fetchPermsExplorer,
  fetchTemplateApplyTargets,
  updatePermissionTemplate,
  updateRolePermissions,
} from '@/lib/api/dashboard/whitelist/perms';
import { PermsBreadcrumbBar } from './PermsBreadcrumbBar';
import { PermsFolderList } from './PermsFolderList';
import { PermsFileList } from './PermsFileList';
import { PermsEditorDeck } from './PermsEditorDeck';
import { ApplyTemplateConfirmModal } from './ApplyTemplateConfirmModal';
import {
  cascadePermissionToggle,
  parseValidatedPermsSchema,
} from './permsHierarchySanitizer';
import type {
  ApplyTemplateTargetRole,
  PermissionTemplateDto,
  PermsFolderNode,
  PermsFileNode,
  PermsRoleSchema,
  PermsEditorTab,
  PermsServerSummary,
  ExplorerView,
} from '@/lib/model/whitelist/perms';

const TEMPLATES_FOLDER_ID = '__templates__';

function buildTemplatesFolder(templates: PermissionTemplateDto[]): PermsFolderNode {
  return {
    id: TEMPLATES_FOLDER_ID,
    name: 'Templates',
    files: templates.map((tpl) => ({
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
    })),
  };
}

export const PersonnelPermsCoordinator: React.FC = () => {
  const { toast } = useToast();
  const [loading, setLoading] = useState(true);
  const [folders, setFolders] = useState<PermsFolderNode[]>([]);
  const [templates, setTemplates] = useState<PermissionTemplateDto[]>([]);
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
          const nextFolders =
            loadedTemplates.length > 0
              ? [buildTemplatesFolder(loadedTemplates), ...designationFolders]
              : designationFolders;
          setFolders(nextFolders);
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
