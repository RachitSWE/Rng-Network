import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import { WhitelistLandingRedirect } from '../WhitelistLandingRedirect';
import { useEffectivePermissions } from '@/components/dashboard/layout/EffectivePermissionsContext';

const replaceMock = vi.fn();

vi.mock('next/navigation', () => ({
  useRouter: () => ({ replace: replaceMock }),
}));

vi.mock('@/components/dashboard/layout/EffectivePermissionsContext', () => ({
  useEffectivePermissions: vi.fn(),
}));

describe('WhitelistLandingRedirect', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  const makePermsMock = (allowed: string[], loading = false) => ({
    effectivePermissions: null,
    loading,
    isPreviewMode: false,
    previewRoleId: null,
    previewRoleName: null,
    callerMaxRankWeight: 4,
    refreshPermissions: vi.fn(),
    enterPreviewMode: vi.fn(),
    exitPreviewMode: vi.fn(),
    hasPermission: (...path: string[]) => allowed.includes(path[path.length - 1]),
    hasServerPermission: () => false,
    isRouteAllowed: () => true,
  });

  it('redirects to /dashboard/whitelist/staff first when staff is enabled', async () => {
    vi.mocked(useEffectivePermissions).mockReturnValue(makePermsMock(['staff', 'roles', 'perms']));
    render(<WhitelistLandingRedirect />);
    await waitFor(() => {
      expect(replaceMock).toHaveBeenCalledWith('/dashboard/whitelist/staff');
    });
  });

  it('redirects to /dashboard/whitelist/roles when staff is disabled and roles is enabled', async () => {
    vi.mocked(useEffectivePermissions).mockReturnValue(makePermsMock(['roles', 'perms']));
    render(<WhitelistLandingRedirect />);
    await waitFor(() => {
      expect(replaceMock).toHaveBeenCalledWith('/dashboard/whitelist/roles');
    });
  });

  it('redirects to /dashboard/whitelist/perms when only perms is enabled', async () => {
    vi.mocked(useEffectivePermissions).mockReturnValue(makePermsMock(['perms']));
    render(<WhitelistLandingRedirect />);
    await waitFor(() => {
      expect(replaceMock).toHaveBeenCalledWith('/dashboard/whitelist/perms');
    });
  });

  it('renders Access Restricted when all three sub-tabs are disabled', () => {
    vi.mocked(useEffectivePermissions).mockReturnValue(makePermsMock([]));
    render(<WhitelistLandingRedirect />);
    expect(replaceMock).not.toHaveBeenCalled();
    expect(screen.getByText('Access Restricted')).toBeInTheDocument();
  });
});
