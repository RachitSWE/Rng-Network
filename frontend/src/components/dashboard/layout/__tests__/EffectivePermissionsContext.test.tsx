import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import {
  EffectivePermissionsProvider,
  useEffectivePermissions,
} from '../EffectivePermissionsContext';
import * as permsApi from '@/lib/api/dashboard/whitelist/perms';
import * as clientApi from '@/lib/api/core/client';

vi.mock('@/lib/api/core/client', () => ({
  getStoredAccessToken: vi.fn().mockReturnValue('mock-token'),
  getStoredPreviewRoleId: vi.fn().mockReturnValue(null),
  setStoredPreviewRoleId: vi.fn(),
  clearStoredPreviewRoleId: vi.fn(),
}));

vi.mock('@/lib/api/dashboard/whitelist/perms', () => ({
  fetchMyEffectivePermissions: vi.fn(),
}));

const Probe: React.FC = () => {
  const { loading, hasPermission, isRouteAllowed } = useEffectivePermissions();
  if (loading) return <div>loading</div>;
  return (
    <div>
      <span data-testid="whitelist-enabled">
        {String(hasPermission('dashboard', 'dashboard.whitelist'))}
      </span>
      <span data-testid="whitelist-full-access">
        {String(hasPermission('dashboard', 'dashboard.whitelist', 'staff', 'fullAccess'))}
      </span>
      <span data-testid="route-root">{String(isRouteAllowed('/dashboard/whitelist'))}</span>
      <span data-testid="route-staff">{String(isRouteAllowed('/dashboard/whitelist/staff'))}</span>
      <span data-testid="route-roles">{String(isRouteAllowed('/dashboard/whitelist/roles'))}</span>
      <span data-testid="route-perms">{String(isRouteAllowed('/dashboard/whitelist/perms'))}</span>
    </div>
  );
};

describe('EffectivePermissionsContext boolean leaf evaluation', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(clientApi.getStoredAccessToken).mockReturnValue('mock-token');
  });

  it('returns true for nested dashboard.whitelist.staff.fullAccess and sub-routes when enabled', async () => {
    vi.mocked(permsApi.fetchMyEffectivePermissions).mockResolvedValue({
      success: true,
      data: {
        userId: '50',
        rolesEvaluated: ['des_sec:R6 Role'],
        isPreviewMode: false,
        previewRoleId: null,
        previewRoleName: null,
        callerMaxRankWeight: 6,
        permissions: {
          dashboard: { enabled: true },
          'dashboard.whitelist': {
            enabled: true,
            staff: { enabled: true, fullAccess: true },
            roles: { enabled: false },
            perms: { enabled: false },
          },
        },
      },
    });

    render(
      <EffectivePermissionsProvider>
        <Probe />
      </EffectivePermissionsProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId('whitelist-enabled')).toHaveTextContent('true');
    });
    expect(screen.getByTestId('whitelist-full-access')).toHaveTextContent('true');
    expect(screen.getByTestId('route-root')).toHaveTextContent('true');
    expect(screen.getByTestId('route-staff')).toHaveTextContent('true');
    expect(screen.getByTestId('route-roles')).toHaveTextContent('false');
    expect(screen.getByTestId('route-perms')).toHaveTextContent('false');
  });

  it('allows /dashboard/whitelist root when roles=true & staff=false while denying /staff, and denies root when all sub-tabs disabled', async () => {
    vi.mocked(permsApi.fetchMyEffectivePermissions).mockResolvedValue({
      success: true,
      data: {
        userId: '50',
        rolesEvaluated: ['des_sec:R6 Role'],
        isPreviewMode: false,
        previewRoleId: null,
        previewRoleName: null,
        callerMaxRankWeight: 6,
        permissions: {
          dashboard: { enabled: true },
          'dashboard.whitelist': {
            enabled: true,
            staff: { enabled: false, fullAccess: true },
            roles: { enabled: true },
            perms: { enabled: false },
          },
        },
      },
    });

    render(
      <EffectivePermissionsProvider>
        <Probe />
      </EffectivePermissionsProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId('whitelist-enabled')).toHaveTextContent('true');
    });
    expect(screen.getByTestId('whitelist-full-access')).toHaveTextContent('false');
    expect(screen.getByTestId('route-root')).toHaveTextContent('true');
    expect(screen.getByTestId('route-staff')).toHaveTextContent('false');
    expect(screen.getByTestId('route-roles')).toHaveTextContent('true');
    expect(screen.getByTestId('route-perms')).toHaveTextContent('false');
  });

  it('denies /dashboard/whitelist root when all three sub-tabs are disabled even if whitelist.enabled is true', async () => {
    vi.mocked(permsApi.fetchMyEffectivePermissions).mockResolvedValue({
      success: true,
      data: {
        userId: '50',
        rolesEvaluated: ['des_sec:R6 Role'],
        isPreviewMode: false,
        previewRoleId: null,
        previewRoleName: null,
        callerMaxRankWeight: 6,
        permissions: {
          dashboard: { enabled: true },
          'dashboard.whitelist': {
            enabled: true,
            staff: { enabled: false, fullAccess: true },
            roles: { enabled: false },
            perms: { enabled: false },
          },
        },
      },
    });

    render(
      <EffectivePermissionsProvider>
        <Probe />
      </EffectivePermissionsProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId('route-root')).toHaveTextContent('false');
    });
    expect(screen.getByTestId('whitelist-full-access')).toHaveTextContent('false');
  });
});
