import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { DashboardSidebarNav } from '../DashboardSidebarNav';
import { useEffectivePermissions } from '../EffectivePermissionsContext';
import * as serversApi from '@/lib/api/dashboard/servers';

vi.mock('next/navigation', () => ({
  usePathname: () => '/dashboard/account',
  useRouter: () => ({ push: vi.fn(), replace: vi.fn() }),
}));

vi.mock('../EffectivePermissionsContext', () => ({
  useEffectivePermissions: vi.fn(),
}));

vi.mock('@/lib/api/dashboard/servers', () => ({
  fetchUserManagedServers: vi.fn(),
}));

vi.mock('@/lib/api/auth/session', () => ({
  logout: vi.fn().mockResolvedValue(undefined),
}));

vi.mock('@/lib/api/auth/discord', () => ({
  getDiscordAvatarUrl: () => null,
}));

describe('DashboardSidebarNav', () => {
  const exitPreviewMode = vi.fn().mockResolvedValue(undefined);

  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(serversApi.fetchUserManagedServers).mockResolvedValue({
      success: true,
      data: [],
    });
  });

  it('filters sidebar links by effective permissions and renders Exit Preview button in preview mode', () => {
    vi.mocked(useEffectivePermissions).mockReturnValue({
      effectivePermissions: null,
      loading: false,
      isPreviewMode: true,
      previewRoleId: 'des_tech:Junior Dev',
      previewRoleName: 'Junior Dev',
      callerMaxRankWeight: 9,
      refreshPermissions: vi.fn(),
      enterPreviewMode: vi.fn(),
      exitPreviewMode,
      hasPermission: (...path: string[]) => {
        const key = path[path.length - 1];
        return key === 'dashboard' || key === 'dashboard.embeds' || key === 'dashboard.account';
      },
      hasServerPermission: () => false,
      isRouteAllowed: () => true,
    });

    render(
      <DashboardSidebarNav
        user={{
          id: 1,
          email: 'chief@rng.gg',
          fullName: 'Chief',
          role: 'ROLE_CHIEF_HIGH_COMMAND',
          designations: 'Supreme',
          roles: 'Chief High Command',
          status: 'ACTIVE',
          discordLinked: false,
        }}
      />
    );

    expect(screen.getByText('Embed Builder')).toBeInTheDocument();
    expect(screen.getByText('Account')).toBeInTheDocument();
    expect(screen.queryByText('Servers')).not.toBeInTheDocument();
    expect(screen.queryByText('Whitelist')).not.toBeInTheDocument();
    expect(screen.queryByText('Bot Modules')).not.toBeInTheDocument();
    expect(screen.queryByText('Personnel')).not.toBeInTheDocument();

    const exitBtns = screen.getAllByRole('button', { name: /Exit Preview \(Junior Dev\)/i });
    expect(exitBtns.length).toBeGreaterThan(0);
    fireEvent.click(exitBtns[0]);
    expect(exitPreviewMode).toHaveBeenCalledTimes(1);
  });

  it('shows Admin badge on Whitelist link for custom ROLE_USER when fullAccess is true', () => {
    vi.mocked(useEffectivePermissions).mockReturnValue({
      effectivePermissions: {
        userId: '50',
        rolesEvaluated: ['des_sec:Security Lead'],
        isPreviewMode: false,
        previewRoleId: null,
        previewRoleName: null,
        callerMaxRankWeight: 4,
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
      loading: false,
      isPreviewMode: false,
      previewRoleId: null,
      previewRoleName: null,
      callerMaxRankWeight: 4,
      refreshPermissions: vi.fn(),
      enterPreviewMode: vi.fn(),
      exitPreviewMode,
      hasPermission: (...path: string[]) => {
        const leaf = path[path.length - 1];
        return (
          leaf === 'dashboard' ||
          leaf === 'dashboard.whitelist' ||
          leaf === 'staff' ||
          leaf === 'fullAccess'
        );
      },
      hasServerPermission: () => false,
      isRouteAllowed: () => true,
    });

    render(
      <DashboardSidebarNav
        user={{
          id: 50,
          email: 'lead@rng.com',
          fullName: 'Security Lead',
          role: 'ROLE_USER',
          designations: 'Security Ops',
          roles: 'Security Ops:Security Lead',
          status: 'ACTIVE',
          discordLinked: true,
        }}
      />
    );

    expect(screen.getByText('Whitelist')).toBeInTheDocument();
    expect(screen.getByText('Admin')).toBeInTheDocument();
    expect(screen.queryByText('Scoped')).not.toBeInTheDocument();
    expect(screen.queryByText('Personnel')).not.toBeInTheDocument();
  });

  it('shows Whitelist link when only roles sub-tab is enabled and staff is disabled', () => {
    vi.mocked(useEffectivePermissions).mockReturnValue({
      effectivePermissions: {
        userId: '51',
        rolesEvaluated: ['des_tech:Senior Dev'],
        isPreviewMode: false,
        previewRoleId: null,
        previewRoleName: null,
        callerMaxRankWeight: 2,
        permissions: {
          dashboard: { enabled: true },
          'dashboard.whitelist': {
            enabled: true,
            staff: { enabled: false, fullAccess: false },
            roles: { enabled: true },
            perms: { enabled: false },
          },
        },
      },
      loading: false,
      isPreviewMode: false,
      previewRoleId: null,
      previewRoleName: null,
      callerMaxRankWeight: 2,
      refreshPermissions: vi.fn(),
      enterPreviewMode: vi.fn(),
      exitPreviewMode,
      hasPermission: (...path: string[]) => {
        const leaf = path[path.length - 1];
        return leaf === 'dashboard' || leaf === 'dashboard.whitelist' || leaf === 'roles';
      },
      hasServerPermission: () => false,
      isRouteAllowed: () => true,
    });

    render(
      <DashboardSidebarNav
        user={{
          id: 51,
          email: 'dev@rng.com',
          fullName: 'Senior Dev',
          role: 'ROLE_USER',
          designations: 'Ministry of Tech',
          roles: 'Ministry of Tech:Senior Dev',
          status: 'ACTIVE',
          discordLinked: true,
        }}
      />
    );

    expect(screen.getByText('Whitelist')).toBeInTheDocument();
    expect(screen.queryByText('Personnel')).not.toBeInTheDocument();
  });
});
