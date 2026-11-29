import { httpClient, withTokenConfig } from '../../core/client';
import type { ApiResponse } from '../../core/types';
import type {
  MatrixRankItem,
  MatrixDesignationItem,
  PopoverRoleItem,
  RoleHierarchyMatrixPayload,
  DynamicDesignationRoleItem,
} from '../../../model/whitelist/roles';

export type {
  MatrixRankItem,
  MatrixDesignationItem,
  PopoverRoleItem,
  RoleHierarchyMatrixPayload,
  DynamicDesignationRoleItem,
};

export async function fetchRoleHierarchyMatrix(
  accessToken?: string
): Promise<ApiResponse<RoleHierarchyMatrixPayload>> {
  return httpClient.get<RoleHierarchyMatrixPayload>(
    '/whitelist/roles/matrix',
    withTokenConfig(accessToken)
  );
}

export async function addRoleToMatrix(
  payload: {
    rankWeight: number;
    designationId: string;
    name: string;
  },
  accessToken?: string
): Promise<ApiResponse<RoleHierarchyMatrixPayload>> {
  return httpClient.post<RoleHierarchyMatrixPayload>(
    '/whitelist/roles/matrix/roles',
    payload,
    withTokenConfig(accessToken)
  );
}

export async function addDesignationToMatrix(
  payload: { name: string },
  accessToken?: string
): Promise<ApiResponse<RoleHierarchyMatrixPayload>> {
  return httpClient.post<RoleHierarchyMatrixPayload>(
    '/whitelist/roles/matrix/designations',
    payload,
    withTokenConfig(accessToken)
  );
}

export async function addRankToMatrix(
  payload: {
    code: string;
    weight: number;
    position?: 'prepend' | 'append';
  },
  accessToken?: string
): Promise<ApiResponse<RoleHierarchyMatrixPayload>> {
  return httpClient.post<RoleHierarchyMatrixPayload>(
    '/whitelist/roles/matrix/ranks',
    payload,
    withTokenConfig(accessToken)
  );
}

export async function updateRoleInMatrix(
  roleId: string,
  payload: { name: string },
  accessToken?: string
): Promise<ApiResponse<RoleHierarchyMatrixPayload>> {
  return httpClient.patch<RoleHierarchyMatrixPayload>(
    `/whitelist/roles/matrix/roles/${roleId}`,
    payload,
    withTokenConfig(accessToken)
  );
}

export async function updateDesignationInMatrix(
  designationId: string,
  payload: { name: string },
  accessToken?: string
): Promise<ApiResponse<RoleHierarchyMatrixPayload>> {
  return httpClient.patch<RoleHierarchyMatrixPayload>(
    `/whitelist/roles/matrix/designations/${designationId}`,
    payload,
    withTokenConfig(accessToken)
  );
}

export async function updateRankInMatrix(
  rankWeight: number,
  payload: { code: string; weight: number },
  accessToken?: string
): Promise<ApiResponse<RoleHierarchyMatrixPayload>> {
  return httpClient.patch<RoleHierarchyMatrixPayload>(
    `/whitelist/roles/matrix/ranks/${rankWeight}`,
    payload,
    withTokenConfig(accessToken)
  );
}

export async function deleteRoleFromMatrix(
  roleId: string,
  accessToken?: string
): Promise<ApiResponse<RoleHierarchyMatrixPayload>> {
  return httpClient.delete<RoleHierarchyMatrixPayload>(
    `/whitelist/roles/matrix/roles/${roleId}`,
    withTokenConfig(accessToken)
  );
}

export async function deleteDesignationFromMatrix(
  designationId: string,
  accessToken?: string
): Promise<ApiResponse<RoleHierarchyMatrixPayload>> {
  return httpClient.delete<RoleHierarchyMatrixPayload>(
    `/whitelist/roles/matrix/designations/${designationId}`,
    withTokenConfig(accessToken)
  );
}

export async function deleteRankFromMatrix(
  rankWeight: number,
  accessToken?: string
): Promise<ApiResponse<RoleHierarchyMatrixPayload>> {
  return httpClient.delete<RoleHierarchyMatrixPayload>(
    `/whitelist/roles/matrix/ranks/${rankWeight}`,
    withTokenConfig(accessToken)
  );
}

export async function mutateRoleHierarchyMatrix(
  action: { type: string; [key: string]: unknown },
  accessToken?: string
): Promise<ApiResponse<RoleHierarchyMatrixPayload>> {
  return httpClient.post<RoleHierarchyMatrixPayload>(
    '/whitelist/roles/matrix',
    action,
    withTokenConfig(accessToken)
  );
}

export async function fetchDesignationRoles(
  accessToken?: string
): Promise<ApiResponse<{ designations: DynamicDesignationRoleItem[] }>> {
  return httpClient.get<{ designations: DynamicDesignationRoleItem[] }>(
    '/whitelist/roles/designation-roles',
    withTokenConfig(accessToken)
  );
}
