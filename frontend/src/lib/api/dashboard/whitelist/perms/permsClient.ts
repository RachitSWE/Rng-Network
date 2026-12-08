import { httpClient, withTokenConfig } from '@/lib/api/core/client';
import type { ApiResponse } from '@/lib/api/core/types';
import type {
  ApplyTemplateResult,
  ApplyTemplateTargetRole,
  CreatePermissionTemplateRequest,
  EffectivePermissions,
  PermissionTemplateDto,
  PermsExplorerResponse,
  PermsObject,
  PreviewRoleOption,
  RolePermissionsDto,
  UpdatePermissionTemplateMetadataRequest,
} from '@/lib/model/whitelist/perms';

export async function fetchPermsExplorer(
  token?: string
): Promise<ApiResponse<PermsExplorerResponse>> {
  return httpClient.get<PermsExplorerResponse>(
    '/whitelist/perms/explorer',
    withTokenConfig(token)
  );
}

export async function fetchAllRolePermissions(
  token?: string
): Promise<ApiResponse<RolePermissionsDto[]>> {
  return httpClient.get<RolePermissionsDto[]>(
    '/whitelist/perms',
    withTokenConfig(token)
  );
}

export async function fetchRolePermissions(
  roleId: string,
  token?: string
): Promise<ApiResponse<RolePermissionsDto>> {
  return httpClient.get<RolePermissionsDto>(
    `/whitelist/perms/${encodeURIComponent(roleId)}`,
    withTokenConfig(token)
  );
}

export async function updateRolePermissions(
  roleId: string,
  permissions: PermsObject,
  version: number,
  token?: string
): Promise<ApiResponse<RolePermissionsDto>> {
  return httpClient.put<RolePermissionsDto>(
    `/whitelist/perms/${encodeURIComponent(roleId)}`,
    { permissions, version },
    withTokenConfig(token)
  );
}

export async function resetRolePermissions(
  roleId: string,
  token?: string
): Promise<ApiResponse<RolePermissionsDto>> {
  return httpClient.post<RolePermissionsDto>(
    `/whitelist/perms/reset/${encodeURIComponent(roleId)}`,
    {},
    withTokenConfig(token)
  );
}

export async function fetchMyEffectivePermissions(
  previewRoleId?: string | null,
  token?: string
): Promise<ApiResponse<EffectivePermissions>> {
  const headers: Record<string, string> = {};
  if (previewRoleId) {
    headers['X-Preview-Role-Id'] = previewRoleId;
  }
  return httpClient.get<EffectivePermissions>(
    '/whitelist/perms/me',
    withTokenConfig(token, { headers })
  );
}

export async function fetchPreviewRoleOptions(
  token?: string
): Promise<ApiResponse<PreviewRoleOption[]>> {
  return httpClient.get<PreviewRoleOption[]>(
    '/whitelist/perms/preview-options',
    withTokenConfig(token)
  );
}

export async function fetchPermissionTemplates(
  token?: string
): Promise<ApiResponse<PermissionTemplateDto[]>> {
  return httpClient.get<PermissionTemplateDto[]>(
    '/whitelist/perms/templates',
    withTokenConfig(token)
  );
}

export async function createPermissionTemplate(
  payload: CreatePermissionTemplateRequest,
  token?: string
): Promise<ApiResponse<PermissionTemplateDto>> {
  return httpClient.post<PermissionTemplateDto>(
    '/whitelist/perms/templates',
    payload,
    withTokenConfig(token)
  );
}

export async function updatePermissionTemplate(
  templateId: string,
  permissions: PermsObject,
  version: number,
  token?: string
): Promise<ApiResponse<PermissionTemplateDto>> {
  return httpClient.put<PermissionTemplateDto>(
    `/whitelist/perms/templates/${encodeURIComponent(templateId)}`,
    { permissions, version },
    withTokenConfig(token)
  );
}

export async function updatePermissionTemplateMetadata(
  templateId: string,
  payload: UpdatePermissionTemplateMetadataRequest,
  token?: string
): Promise<ApiResponse<PermissionTemplateDto>> {
  return httpClient.patch<PermissionTemplateDto>(
    `/whitelist/perms/templates/${encodeURIComponent(templateId)}`,
    payload,
    withTokenConfig(token)
  );
}

export async function deletePermissionTemplate(
  templateId: string,
  version: number,
  token?: string
): Promise<ApiResponse<null>> {
  return httpClient.delete<null>(
    `/whitelist/perms/templates/${encodeURIComponent(templateId)}?version=${encodeURIComponent(String(version))}`,
    withTokenConfig(token)
  );
}

export async function fetchTemplateApplyTargets(
  templateId: string,
  token?: string
): Promise<ApiResponse<ApplyTemplateTargetRole[]>> {
  return httpClient.get<ApplyTemplateTargetRole[]>(
    `/whitelist/perms/templates/${encodeURIComponent(templateId)}/targets`,
    withTokenConfig(token)
  );
}

export async function applyPermissionTemplate(
  templateId: string,
  targetRoleIds: string[],
  token?: string
): Promise<ApiResponse<ApplyTemplateResult>> {
  return httpClient.post<ApplyTemplateResult>(
    `/whitelist/perms/templates/${encodeURIComponent(templateId)}/apply`,
    { targetRoleIds },
    withTokenConfig(token)
  );
}
