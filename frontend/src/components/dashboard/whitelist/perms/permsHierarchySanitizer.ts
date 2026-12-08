import type { PermsObject, PermsRoleSchema } from '@/lib/model/whitelist/perms';

const SERVER_SUB_FEATURES = ['settings', 'botconfig', 'embeds', 'analytics'] as const;

export function isRecord(value: unknown): value is PermsObject {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

export function isSectionEnabled(
  permissions: PermsObject | undefined,
  sectionKey: string
): boolean {
  if (!permissions) return false;
  const section = permissions[sectionKey];
  return isRecord(section) && section.enabled === true;
}

export function parseValidatedPermsSchema(text: string): PermsRoleSchema | null {
  try {
    const parsed: unknown = JSON.parse(text);
    if (!isRecord(parsed) || !isRecord(parsed.permissions) || !isRecord(parsed.metadata)) {
      return null;
    }
    return parsed as unknown as PermsRoleSchema;
  } catch {
    return null;
  }
}

function zeroBooleansInRecord(
  node: PermsObject,
  excludedKey?: string,
  depth = 0
): PermsObject {
  if (depth > 10) return node;
  const next: PermsObject = {};
  for (const [key, val] of Object.entries(node)) {
    if (excludedKey && key === excludedKey) {
      next[key] = val;
    } else if (typeof val === 'boolean') {
      next[key] = false;
    } else if (isRecord(val)) {
      next[key] = zeroBooleansInRecord(val, undefined, depth + 1);
    } else {
      next[key] = val;
    }
  }
  return next;
}

function setNestedBoolean(
  target: PermsObject,
  path: string[],
  val: boolean
): PermsObject {
  if (path.length === 0) return target;
  const [head, ...tail] = path;
  if (tail.length === 0) {
    return { ...target, [head]: val };
  }
  const child = isRecord(target[head]) ? target[head] : {};
  return {
    ...target,
    [head]: setNestedBoolean(child, tail, val),
  };
}

function clampRecordAtPath(target: PermsObject, path: string[]): PermsObject {
  if (path.length === 0) {
    return zeroBooleansInRecord(target, 'enabled');
  }
  const [head, ...tail] = path;
  const child = target[head];
  if (!isRecord(child)) {
    return target;
  }
  return {
    ...target,
    [head]: clampRecordAtPath(child, tail),
  };
}

function disableDashboardSiblings(permissions: PermsObject): PermsObject {
  const next: PermsObject = {};
  for (const [key, entryVal] of Object.entries(permissions)) {
    if (key.startsWith('dashboard.')) {
      if (typeof entryVal === 'boolean') {
        next[key] = false;
      } else if (isRecord(entryVal)) {
        next[key] = zeroBooleansInRecord(entryVal);
      } else {
        next[key] = entryVal;
      }
    } else {
      next[key] = entryVal;
    }
  }
  return next;
}

function seedUnseededServerNodeIfNeeded(
  permissions: PermsObject,
  path: string[]
): PermsObject {
  if (path.length !== 5 || path[0] !== 'dashboard.servers' || path[4] !== 'enabled') {
    return permissions;
  }
  if (!isSectionEnabled(permissions, 'dashboard') || !isSectionEnabled(permissions, 'dashboard.servers')) {
    return permissions;
  }
  const [, serversMapKey, slug] = path;
  const serversSection = permissions['dashboard.servers'];
  const collection = isRecord(serversSection) ? serversSection[serversMapKey] : undefined;
  const existingServer = isRecord(collection) ? collection[slug] : undefined;
  if (isRecord(existingServer)) {
    return permissions;
  }
  const seededServer: PermsObject = { enabled: true };
  for (const feat of SERVER_SUB_FEATURES) {
    seededServer[feat] = { enabled: true };
  }
  const nextServersSection: PermsObject = isRecord(serversSection) ? { ...serversSection } : {};
  const nextCollection: PermsObject = isRecord(collection) ? { ...collection } : {};
  nextCollection[slug] = seededServer;
  nextServersSection[serversMapKey] = nextCollection;
  return {
    ...permissions,
    'dashboard.servers': nextServersSection,
  };
}

export function cascadePermissionToggle(
  permissions: PermsObject,
  path: string[],
  val: boolean
): PermsObject {
  const prepared = seedUnseededServerNodeIfNeeded(permissions, path);
  const updated = setNestedBoolean(prepared, path, val);
  if (val || path.length < 2) {
    return updated;
  }

  if (path.length === 2 && path[0] === 'dashboard' && path[1] === 'enabled') {
    return disableDashboardSiblings(updated);
  }

  if (path[path.length - 1] !== 'enabled') {
    return updated;
  }

  return clampRecordAtPath(updated, path.slice(0, -1));
}
