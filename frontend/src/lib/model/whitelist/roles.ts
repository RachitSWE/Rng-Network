export interface MatrixRankItem {
  weight: number;
  code: string;
}

export interface MatrixDesignationItem {
  id: string;
  name: string;
}

export interface PopoverRoleItem {
  id: string;
  name: string;
}

export interface RoleHierarchyMatrixPayload {
  ranks: MatrixRankItem[];
  designations: MatrixDesignationItem[];
  cells: Record<string, PopoverRoleItem[]>;
}

export interface DynamicDesignationRoleItem {
  id: string;
  name: string;
  roles: string[];
}
