import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import { WhitelistNavigationTabStrip } from '../WhitelistNavigationTabStrip';
import { useEffectivePermissions } from '@/components/dashboard/layout/EffectivePermissionsContext';

vi.mock('next/navigation', () => ({
  usePathname: () => '/dashboard/whitelist/staff',
}));

vi.mock('@/components/dashboard/layout/EffectivePermissionsContext', () => ({
  useEffectivePermissions: vi.fn(),
}));

describe('WhitelistNavigationTabStrip', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('renders all 3 tabs when staff, roles, and perms are enabled', () => {
    vi.mocked(useEffectivePermissions).mockReturnValue({
      effectivePermissions: null,
      loading: false,
      isPreviewMode: false,
      previewRoleId: null,
      previewRoleName: null,
      callerMaxRankWeight: 9,
      refreshPermissions: vi.fn(),
      enterPreviewMode: vi.fn(),
      exitPreviewMode: vi.fn(),
      hasPermission: () => true,
      hasServerPermission: () => true,
      isRouteAllowed: () => true,
    });

    render(<WhitelistNavigationTabStrip />);

    expect(screen.getByRole('link', { name: /Staff/i })).toHaveAttribute(
      'href',
      '/dashboard/whitelist/staff'
    );
    expect(screen.getByRole('link', { name: /Role Hierarchy/i })).toHaveAttribute(
      'href',
      '/dashboard/whitelist/roles'
    );
    expect(screen.getByRole('link', { name: /Permission Management/i })).toHaveAttribute(
      'href',
      '/dashboard/whitelist/perms'
    );
  });

  it('shows only Role Hierarchy tab when only roles permission is enabled', () => {
    vi.mocked(useEffectivePermissions).mockReturnValue({
      effectivePermissions: null,
      loading: false,
      isPreviewMode: false,
      previewRoleId: null,
      previewRoleName: null,
      callerMaxRankWeight: 4,
      refreshPermissions: vi.fn(),
      enterPreviewMode: vi.fn(),
      exitPreviewMode: vi.fn(),
      hasPermission: (...path: string[]) => path[path.length - 1] === 'roles',
      hasServerPermission: () => false,
      isRouteAllowed: () => true,
    });

    render(<WhitelistNavigationTabStrip />);

    expect(screen.queryByRole('link', { name: /Staff/i })).not.toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Role Hierarchy/i })).toHaveAttribute(
      'href',
      '/dashboard/whitelist/roles'
    );
    expect(screen.queryByRole('link', { name: /Permission Management/i })).not.toBeInTheDocument();
  });
});
