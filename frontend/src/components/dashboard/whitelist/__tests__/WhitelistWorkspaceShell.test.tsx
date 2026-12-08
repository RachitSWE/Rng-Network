import React from 'react';
import { describe, it, expect, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import { WhitelistWorkspaceShell } from '../WhitelistWorkspaceShell';

vi.mock('next/navigation', () => ({
  usePathname: () => '/dashboard/whitelist/staff',
}));

vi.mock('@/components/dashboard/layout/EffectivePermissionsContext', () => ({
  useEffectivePermissions: () => ({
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
  }),
}));

describe('WhitelistWorkspaceShell', () => {
  it('renders single Whitelist Management heading, navigation tabs, and workspace child content', () => {
    render(
      <WhitelistWorkspaceShell>
        <div data-testid="shell-child">Subtab Deck</div>
      </WhitelistWorkspaceShell>
    );

    expect(screen.getByRole('heading', { level: 1, name: /Whitelist Management/i })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Staff/i })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Role Hierarchy/i })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Permission Management/i })).toBeInTheDocument();
    expect(screen.getByTestId('shell-child')).toHaveTextContent('Subtab Deck');
  });
});
