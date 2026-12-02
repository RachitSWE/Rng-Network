import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { PersonnelPermsCoordinator } from '../PersonnelPermsCoordinator';
import * as permsApi from '@/lib/api/dashboard/whitelist/perms';
import type { PermissionTemplateDto, PermsExplorerResponse } from '@/lib/model/whitelist/perms';
import { ToastProvider } from '@/components/common/feedback/ToastProvider';

vi.mock('@/lib/api/core/client', () => ({
  getStoredAccessToken: vi.fn().mockReturnValue('mock-jwt-token'),
}));

vi.mock('@/lib/api/dashboard/whitelist/perms', () => ({
  fetchPermsExplorer: vi.fn(),
  updateRolePermissions: vi.fn(),
  fetchPermissionTemplates: vi.fn(),
  updatePermissionTemplate: vi.fn(),
  fetchTemplateApplyTargets: vi.fn(),
  applyPermissionTemplate: vi.fn(),
}));

function renderWithToast(ui: React.ReactElement) {
  return render(<ToastProvider>{ui}</ToastProvider>);
}

describe('PersonnelPermsCoordinator File Explorer Navigation', () => {
  const samplePerms = {
    dashboard: { enabled: true },
    'dashboard.servers': {
      enabled: true,
      'dashboard.servers.[serverId]': {
        'rednecks-gaming': {
          enabled: true,
          settings: { enabled: true },
          botconfig: { enabled: true },
          embeds: { enabled: true },
          analytics: { enabled: true },
        },
        'rednecks-administrative-center': {
          enabled: true,
          settings: { enabled: true },
          botconfig: { enabled: true },
          embeds: { enabled: true },
          analytics: { enabled: true },
        },
      },
    },
    'dashboard.embeds': { enabled: true },
    'dashboard.botconfig': { enabled: true },
    'dashboard.whitelist': {
      enabled: true,
      staff: { enabled: true, fullAccess: true },
      roles: { enabled: true },
      perms: { enabled: true },
    },
    'dashboard.account': { enabled: true },
  };

  const mockExplorerResponse: PermsExplorerResponse = {
    folders: [
      {
        id: 'des_supreme',
        name: 'Supreme',
        files: [
          {
            id: 'des_supreme:Chief High Command',
            name: 'Chief High Command',
            fileName: 'Chief High Command.json',
            designationId: 'des_supreme',
            designationName: 'Supreme',
            rankWeight: 9,
            rankCode: 'R9',
            schema: {
              title: '(Personnel) (Permission System)',
              metadata: {
                role_name: 'Chief High Command',
                designation_id: 'des_supreme',
                designation_name: 'Supreme',
                code: 'R9',
                weight: 9,
                version: 0,
              },
              permissions: samplePerms,
            },
          },
          {
            id: 'des_supreme:High Command',
            name: 'High Command',
            fileName: 'High Command.json',
            designationId: 'des_supreme',
            designationName: 'Supreme',
            rankWeight: 8,
            rankCode: 'R8',
            schema: {
              title: '(Personnel) (Permission System)',
              metadata: {
                role_name: 'High Command',
                designation_id: 'des_supreme',
                designation_name: 'Supreme',
                code: 'R8',
                weight: 8,
                version: 0,
              },
              permissions: samplePerms,
            },
          },
        ],
      },
      {
        id: 'des_tech',
        name: 'Ministry of Tech',
        files: [
          {
            id: 'des_tech:Minister',
            name: 'Minister',
            fileName: 'Minister.json',
            designationId: 'des_tech',
            designationName: 'Ministry of Tech',
            rankWeight: 5,
            rankCode: 'R5',
            schema: {
              title: '(Personnel) (Permission System)',
              metadata: {
                role_name: 'Minister',
                designation_id: 'des_tech',
                designation_name: 'Ministry of Tech',
                code: 'R5',
                weight: 5,
                version: 0,
              },
              permissions: samplePerms,
            },
          },
        ],
      },
    ],
    servers: [
      { slug: 'rednecks-gaming', name: 'Rednecks Gaming' },
      { slug: 'rednecks-administrative-center', name: 'Rednecks Administrative Center' },
    ],
    labels: {
      dashboard: 'Dashboard',
      'dashboard.servers': 'Dashboard : Servers',
      'dashboard.embeds': 'Dashboard : Embeds',
      'dashboard.botconfig': 'Dashboard : Botconfig',
      'dashboard.whitelist': 'Dashboard : Whitelist',
      'dashboard.account': 'Dashboard : Account',
      settings: 'Settings',
      botconfig: 'Botconfig',
      embeds: 'Embeds',
      analytics: 'Analytics',
    },
  };

  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(permsApi.fetchPermsExplorer).mockResolvedValue({
      success: true,
      data: mockExplorerResponse,
    });
    vi.mocked(permsApi.fetchPermissionTemplates).mockResolvedValue({
      success: true,
      data: [],
    });
    vi.mocked(permsApi.updateRolePermissions).mockResolvedValue({
      success: true,
      data: {
        roleId: 'des_supreme:Chief High Command',
        designationId: 'des_supreme',
        designationName: 'Supreme',
        roleName: 'Chief High Command',
        rankWeight: 9,
        rankCode: 'R9',
        permissions: samplePerms,
        labels: mockExplorerResponse.labels,
        version: 1,
        updatedBy: 'chief@rng.gg',
        updatedAt: '2026-11-25T12:00:00Z',
      },
    });
  });

  it('renders root view with designation folders', async () => {
    renderWithToast(<PersonnelPermsCoordinator />);

    expect(
      screen.getByText(/Synchronizing Role Hierarchy/i)
    ).toBeInTheDocument();

    await waitFor(() => {
      expect(screen.getByText('Hierarchy')).toBeInTheDocument();
    });

    // Root folder cards are rendered
    expect(screen.getByText('Supreme')).toBeInTheDocument();
    expect(screen.getByText('Ministry of Tech')).toBeInTheDocument();
    expect(screen.getByText('2 files')).toBeInTheDocument();
    expect(screen.getByText('1 file')).toBeInTheDocument();
    // Search bar is visible at root
    expect(screen.getByPlaceholderText('Search directory...')).toBeInTheDocument();
  });

  it('navigates into a folder and opens a role file in the editor', async () => {
    renderWithToast(<PersonnelPermsCoordinator />);

    await waitFor(() => {
      expect(screen.getByText('Supreme')).toBeInTheDocument();
    });

    // 1. Click on "Supreme" folder card
    const supremeFolder = screen.getByRole('button', {
      name: /Open designation folder Supreme/i,
    });
    fireEvent.click(supremeFolder);

    // 2. Folder view shows the files inside "Supreme" and search bar remains visible
    await waitFor(() => {
      expect(screen.getByText('Chief High Command.json')).toBeInTheDocument();
      expect(screen.getByText('High Command.json')).toBeInTheDocument();
      expect(screen.getByPlaceholderText('Search directory...')).toBeInTheDocument();
    });

    // 3. Click on "Chief High Command.json" file card
    const fileCard = screen.getByRole('button', {
      name: /Open role file Chief High Command\.json/i,
    });
    fireEvent.click(fileCard);

    // 4. File editor deck is mounted and search bar is HIDDEN
    await waitFor(() => {
      expect(screen.getByLabelText('Visual RBAC')).toBeInTheDocument();
      expect(screen.getByLabelText('JSON Schema')).toBeInTheDocument();
      // Search bar is deleted/hidden when file is open
      expect(screen.queryByPlaceholderText(/Search/i)).not.toBeInTheDocument();
    });

    // 5. Switch to JSON Schema tab
    const jsonTab = screen.getByLabelText('JSON Schema');
    fireEvent.click(jsonTab);

    // 6. JSON Editor is displayed with valid schema
    await waitFor(() => {
      expect(screen.getByText('Valid JSON Schema')).toBeInTheDocument();
      expect(screen.getByText('Format JSON')).toBeInTheDocument();
      const textarea = screen.getByLabelText('JSON Schema Editor') as HTMLTextAreaElement;
      expect(textarea.value).toContain('Chief High Command');
      expect(textarea.value).toContain('Supreme');
    });

    // 7. Click "Back" in the breadcrumbs bar to return to folder view
    const backBtn = screen.getByRole('button', {
      name: /Navigate to previous directory level/i,
    });
    fireEvent.click(backBtn);

    // 8. We are back in the "Supreme" folder view and search bar is visible again
    await waitFor(() => {
      expect(screen.getByText('Chief High Command.json')).toBeInTheDocument();
      expect(screen.getByPlaceholderText('Search directory...')).toBeInTheDocument();
    });

    // 9. Click "Back" again to return to root
    fireEvent.click(backBtn);

    // 10. We are back at the Root folder list
    await waitFor(() => {
      expect(screen.getByText('Ministry of Tech')).toBeInTheDocument();
      expect(screen.getByPlaceholderText('Search directory...')).toBeInTheDocument();
    });
  });

  it('filters folders at root using search query', async () => {
    renderWithToast(<PersonnelPermsCoordinator />);

    await waitFor(() => {
      expect(screen.getByText('Supreme')).toBeInTheDocument();
    });

    const searchInput = screen.getByPlaceholderText(/Search directory/i);
    fireEvent.change(searchInput, { target: { value: 'Tech' } });

    expect(screen.getByText('Ministry of Tech')).toBeInTheDocument();
    expect(screen.queryByText('Supreme')).not.toBeInTheDocument();
  });

  it('renders nested accordions and toggles top-level enablers in header', async () => {
    renderWithToast(<PersonnelPermsCoordinator />);

    await waitFor(() => {
      expect(screen.getByText('Supreme')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /Open designation folder Supreme/i }));
    await waitFor(() => {
      expect(screen.getByText('Chief High Command.json')).toBeInTheDocument();
    });

    fireEvent.click(
      screen.getByRole('button', { name: /Open role file Chief High Command\.json/i })
    );

    // Visual RBAC is active by default
    await waitFor(() => {
      expect(screen.getByText('Dashboard')).toBeInTheDocument();
      expect(screen.getByText('Dashboard : Servers')).toBeInTheDocument();
      expect(screen.queryByText('Dashboard : Personnel')).not.toBeInTheDocument();
      expect(screen.getByText('Dashboard : Whitelist')).toBeInTheDocument();
    });

    // Check direct nested server accordion items under Dashboard : Servers (no SERVERID)
    expect(screen.getByText('Rednecks Gaming')).toBeInTheDocument();
    expect(screen.getByText('Rednecks Administrative Center')).toBeInTheDocument();
    expect(screen.getAllByText('Settings').length).toBeGreaterThan(0);
    expect(screen.getAllByText('Botconfig').length).toBeGreaterThan(0);

    expect(screen.getByText('Staff')).toBeInTheDocument();
    expect(screen.getByText('Full access')).toBeInTheDocument();
    expect(screen.getByText('Roles')).toBeInTheDocument();
    expect(screen.getByText('Permissions')).toBeInTheDocument();

    // Non-expandable items have data-no-chevron
    expect(screen.getByText('Dashboard').parentElement).toHaveAttribute('data-no-chevron', 'true');
    expect(screen.getByText('Dashboard : Embeds').parentElement).toHaveAttribute('data-no-chevron', 'true');

    // Dashboard toggle is on the header
    const dashboardHeaderSwitch = screen.getByRole('switch', {
      name: 'Toggle Dashboard',
    });
    expect(dashboardHeaderSwitch).toHaveAttribute('aria-checked', 'true');

    // Dashboard : Servers toggle is on the header and works identically
    const serversHeaderSwitch = screen.getByRole('switch', {
      name: 'Toggle Dashboard : Servers',
    });
    expect(serversHeaderSwitch).toHaveAttribute('aria-checked', 'true');
    const serverItemSwitch = screen.getByRole('switch', {
      name: 'Toggle Rednecks Gaming',
    });
    expect(serverItemSwitch).toHaveAttribute('aria-disabled', 'false');

    fireEvent.click(serversHeaderSwitch);
    expect(serversHeaderSwitch).toHaveAttribute('aria-checked', 'false');
    expect(serverItemSwitch).toHaveAttribute('aria-disabled', 'true');

    await waitFor(() => {
      expect(screen.getByText(/Careful — you have unsaved policy edits!/i)).toBeInTheDocument();
    });
    fireEvent.click(screen.getByRole('button', { name: /Reset/i }));
    await waitFor(() => {
      expect(serversHeaderSwitch).toHaveAttribute('aria-checked', 'true');
      expect(serverItemSwitch).toHaveAttribute('aria-disabled', 'false');
    });

    const staffSwitch = screen.getByRole('switch', { name: 'Toggle Staff' });
    const fullAccessSwitch = screen.getByRole('switch', { name: 'Toggle Full access' });
    const rolesSwitch = screen.getByRole('switch', { name: 'Toggle Roles' });
    expect(staffSwitch).toHaveAttribute('aria-checked', 'true');
    expect(fullAccessSwitch).not.toBeDisabled();

    fireEvent.click(staffSwitch);
    expect(staffSwitch).toHaveAttribute('aria-checked', 'false');
    expect(fullAccessSwitch).toBeDisabled();
    expect(rolesSwitch).not.toBeDisabled();

    const whitelistHeaderSwitch = screen.getByRole('switch', {
      name: 'Toggle Dashboard : Whitelist',
    });
    expect(whitelistHeaderSwitch).toHaveAttribute('aria-checked', 'true');

    fireEvent.click(whitelistHeaderSwitch);
    expect(whitelistHeaderSwitch).toHaveAttribute('aria-checked', 'false');
    expect(staffSwitch).toBeDisabled();
    expect(rolesSwitch).toBeDisabled();

    // Unsaved changes bar docks
    await waitFor(() => {
      expect(screen.getByText(/Careful — you have unsaved policy edits!/i)).toBeInTheDocument();
    });

    // Revert using Reset button on unsaved changes bar
    const resetBtn = screen.getByRole('button', { name: /Reset/i });
    fireEvent.click(resetBtn);

    await waitFor(() => {
      expect(whitelistHeaderSwitch).toHaveAttribute('aria-checked', 'true');
      expect(staffSwitch).toHaveAttribute('aria-checked', 'true');
    });
  });

  it('allows enabling Dashboard : Servers from false on seeded R5 Minister role', async () => {
    const ministerResponse: PermsExplorerResponse = {
      ...mockExplorerResponse,
      folders: [
        {
          id: 'des_tech',
          name: 'Ministry of Tech',
          files: [
            {
              id: 'des_tech:Minister',
              name: 'Minister',
              fileName: 'Minister.json',
              designationId: 'des_tech',
              designationName: 'Ministry of Tech',
              rankWeight: 5,
              rankCode: 'R5',
              schema: {
                title: '(Personnel) (Permission System)',
                metadata: {
                  role_name: 'Minister',
                  designation_id: 'des_tech',
                  designation_name: 'Ministry of Tech',
                  code: 'R5',
                  weight: 5,
                  version: 0,
                },
                permissions: {
                  ...samplePerms,
                  'dashboard.servers': {
                    enabled: false,
                    'dashboard.servers.[serverId]': {},
                  },
                },
              },
            },
          ],
        },
      ],
    };
    vi.mocked(permsApi.fetchPermsExplorer).mockResolvedValueOnce({
      success: true,
      data: ministerResponse,
    });

    renderWithToast(<PersonnelPermsCoordinator />);

    await waitFor(() => {
      expect(screen.getByText('Ministry of Tech')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /Open designation folder Ministry of Tech/i }));
    await waitFor(() => {
      expect(screen.getByText('Minister.json')).toBeInTheDocument();
    });
    fireEvent.click(screen.getByRole('button', { name: /Open role file Minister\.json/i }));

    const serversHeaderSwitch = await screen.findByRole('switch', {
      name: 'Toggle Dashboard : Servers',
    });
    expect(serversHeaderSwitch).toHaveAttribute('aria-checked', 'false');

    fireEvent.click(serversHeaderSwitch);
    expect(serversHeaderSwitch).toHaveAttribute('aria-checked', 'true');

    const saveBtn = await screen.findByRole('button', { name: /Save Changes/i });
    fireEvent.click(saveBtn);

    await waitFor(() => {
      expect(permsApi.updateRolePermissions).toHaveBeenCalledWith(
        'des_tech:Minister',
        expect.objectContaining({
          'dashboard.servers': expect.objectContaining({ enabled: true }),
        }),
        0,
        'mock-jwt-token'
      );
    });
  });

  it('CVE-2026-29-11-001: cascades false down staff, whitelist, servers, and root dashboard siblings', async () => {
    renderWithToast(<PersonnelPermsCoordinator />);

    await waitFor(() => {
      expect(screen.getByText('Supreme')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /Open designation folder Supreme/i }));
    await waitFor(() => {
      expect(screen.getByText('Chief High Command.json')).toBeInTheDocument();
    });
    fireEvent.click(screen.getByRole('button', { name: /Open role file Chief High Command\.json/i }));

    const staffSwitch = await screen.findByRole('switch', { name: 'Toggle Staff' });
    const fullAccessSwitch = screen.getByRole('switch', { name: 'Toggle Full access' });
    const rolesSwitch = screen.getByRole('switch', { name: 'Toggle Roles' });
    const permsSwitch = screen.getByRole('switch', { name: 'Toggle Permissions' });

    fireEvent.click(staffSwitch);
    expect(staffSwitch).toHaveAttribute('aria-checked', 'false');
    expect(fullAccessSwitch).toHaveAttribute('aria-checked', 'false');
    expect(rolesSwitch).toHaveAttribute('aria-checked', 'true');

    fireEvent.click(screen.getByRole('button', { name: /Reset/i }));
    await waitFor(() => {
      expect(fullAccessSwitch).toHaveAttribute('aria-checked', 'true');
    });

    const whitelistSwitch = screen.getByRole('switch', { name: 'Toggle Dashboard : Whitelist' });
    fireEvent.click(whitelistSwitch);
    expect(whitelistSwitch).toHaveAttribute('aria-checked', 'false');
    expect(staffSwitch).toHaveAttribute('aria-checked', 'false');
    expect(fullAccessSwitch).toHaveAttribute('aria-checked', 'false');
    expect(rolesSwitch).toHaveAttribute('aria-checked', 'false');
    expect(permsSwitch).toHaveAttribute('aria-checked', 'false');

    const serverItemSwitch = screen.getByRole('switch', { name: 'Toggle Rednecks Gaming' });
    const serverSettingsSwitch = screen.getByRole('switch', { name: 'Toggle Rednecks Gaming Settings' });
    fireEvent.click(serverItemSwitch);
    expect(serverItemSwitch).toHaveAttribute('aria-checked', 'false');
    expect(serverSettingsSwitch).toHaveAttribute('aria-checked', 'false');

    const rootDashboardSwitch = screen.getByRole('switch', { name: 'Toggle Dashboard' });
    const embedsSwitch = screen.getByRole('switch', { name: 'Toggle Dashboard : Embeds' });
    fireEvent.click(rootDashboardSwitch);
    expect(rootDashboardSwitch).toHaveAttribute('aria-checked', 'false');
    expect(embedsSwitch).toHaveAttribute('aria-checked', 'false');
    expect(embedsSwitch).toHaveAttribute('aria-disabled', 'true');
    expect(embedsSwitch).toHaveAttribute('tabindex', '-1');

    fireEvent.click(embedsSwitch);
    expect(embedsSwitch).toHaveAttribute('aria-checked', 'false');

    fireEvent.click(screen.getByRole('button', { name: /Save Changes/i }));
    await waitFor(() => {
      expect(permsApi.updateRolePermissions).toHaveBeenCalledWith(
        'des_supreme:Chief High Command',
        expect.objectContaining({
          dashboard: { enabled: false },
          'dashboard.embeds': { enabled: false },
          'dashboard.whitelist': {
            enabled: false,
            staff: { enabled: false, fullAccess: false },
            roles: { enabled: false },
            perms: { enabled: false },
          },
        }),
        0,
        'mock-jwt-token'
      );
    });
  });

  it('syncs server-sanitized JSON back into editor state after saving dirty raw JSON', async () => {
    const sanitizedServerData = {
      ...samplePerms,
      'dashboard.whitelist': {
        enabled: false,
        staff: { enabled: false, fullAccess: false },
        roles: { enabled: false },
        perms: { enabled: false },
      },
    };
    vi.mocked(permsApi.updateRolePermissions).mockResolvedValueOnce({
      success: true,
      data: {
        roleId: 'des_supreme:Chief High Command',
        designationId: 'des_supreme',
        designationName: 'Supreme',
        roleName: 'Chief High Command',
        rankWeight: 9,
        rankCode: 'R9',
        permissions: sanitizedServerData,
        labels: mockExplorerResponse.labels,
        version: 1,
        updatedBy: 'chief@rng.gg',
        updatedAt: '2026-11-29T12:00:00Z',
      },
    });

    renderWithToast(<PersonnelPermsCoordinator />);

    await waitFor(() => {
      expect(screen.getByText('Supreme')).toBeInTheDocument();
    });
    fireEvent.click(screen.getByRole('button', { name: /Open designation folder Supreme/i }));
    await waitFor(() => {
      expect(screen.getByText('Chief High Command.json')).toBeInTheDocument();
    });
    fireEvent.click(screen.getByRole('button', { name: /Open role file Chief High Command\.json/i }));

    fireEvent.click(screen.getByLabelText('JSON Schema'));
    const textarea = await screen.findByLabelText('JSON Schema Editor') as HTMLTextAreaElement;
    const dirtySchema = {
      ...mockExplorerResponse.folders[0].files[0].schema,
      permissions: {
        ...samplePerms,
        'dashboard.whitelist': {
          enabled: false,
          staff: { enabled: true, fullAccess: true },
          roles: { enabled: true },
          perms: { enabled: true },
        },
      },
    };
    fireEvent.change(textarea, { target: { value: JSON.stringify(dirtySchema, null, 2) } });

    fireEvent.click(await screen.findByRole('button', { name: /Save Changes/i }));

    await waitFor(() => {
      expect(textarea.value).toContain('"enabled": false');
      const parsedSynced = JSON.parse(textarea.value);
      expect(parsedSynced.permissions['dashboard.whitelist'].roles.enabled).toBe(false);
      expect(parsedSynced.permissions['dashboard.whitelist'].staff.fullAccess).toBe(false);
    });
  });

  it('F-01/F-02/F-03/F-04 regressions: seeds unseeded server sub-toggles, blocks invalid JSON saves, reverts dirty state on Back, and fail-closes missing dashboard.enabled', async () => {
    const ministerResponse: PermsExplorerResponse = {
      ...mockExplorerResponse,
      folders: [
        {
          id: 'des_tech',
          name: 'Ministry of Tech',
          files: [
            {
              id: 'des_tech:Minister',
              name: 'Minister',
              fileName: 'Minister.json',
              designationId: 'des_tech',
              designationName: 'Ministry of Tech',
              rankWeight: 5,
              rankCode: 'R5',
              schema: {
                title: '(Personnel) (Permission System)',
                metadata: {
                  role_name: 'Minister',
                  designation_id: 'des_tech',
                  designation_name: 'Ministry of Tech',
                  code: 'R5',
                  weight: 5,
                  version: 0,
                },
                permissions: {
                  ...samplePerms,
                  dashboard: {},
                  'dashboard.servers': {
                    enabled: true,
                    'dashboard.servers.[serverId]': {},
                  },
                },
              },
            },
          ],
        },
      ],
    };
    vi.mocked(permsApi.fetchPermsExplorer).mockResolvedValueOnce({
      success: true,
      data: ministerResponse,
    });

    renderWithToast(<PersonnelPermsCoordinator />);

    await waitFor(() => {
      expect(screen.getByText('Ministry of Tech')).toBeInTheDocument();
    });
    fireEvent.click(screen.getByRole('button', { name: /Open designation folder Ministry of Tech/i }));
    await waitFor(() => {
      expect(screen.getByText('Minister.json')).toBeInTheDocument();
    });
    fireEvent.click(screen.getByRole('button', { name: /Open role file Minister\.json/i }));

    const dashboardSwitch = await screen.findByRole('switch', { name: 'Toggle Dashboard' });
    expect(dashboardSwitch).toHaveAttribute('aria-checked', 'false');
    fireEvent.click(dashboardSwitch);
    expect(dashboardSwitch).toHaveAttribute('aria-checked', 'true');

    const serversSwitch = screen.getByRole('switch', { name: 'Toggle Dashboard : Servers' });
    expect(serversSwitch).toHaveAttribute('aria-checked', 'true');
    const settingsSwitch = screen.getByRole('switch', { name: 'Toggle Rednecks Gaming Settings' });
    fireEvent.click(settingsSwitch);
    fireEvent.click(screen.getByRole('button', { name: /Save Changes/i }));
    await waitFor(() => {
      expect(permsApi.updateRolePermissions).toHaveBeenCalledWith(
        'des_tech:Minister',
        expect.objectContaining({
          'dashboard.servers': expect.objectContaining({
            'dashboard.servers.[serverId]': expect.objectContaining({
              'rednecks-gaming': expect.objectContaining({
                enabled: true,
                settings: { enabled: false },
                botconfig: { enabled: true },
              }),
            }),
          }),
        }),
        0,
        'mock-jwt-token'
      );
    });

    vi.mocked(permsApi.updateRolePermissions).mockClear();
    fireEvent.click(screen.getByRole('switch', { name: 'Toggle Dashboard : Servers' }));
    expect(screen.getByRole('switch', { name: 'Toggle Dashboard : Servers' })).toHaveAttribute('aria-checked', 'false');
    fireEvent.click(screen.getByRole('button', { name: /Navigate to previous directory level/i }));
    await waitFor(() => {
      expect(screen.getByText('Minister.json')).toBeInTheDocument();
    });
    fireEvent.click(screen.getByRole('button', { name: /Open role file Minister\.json/i }));
    expect(await screen.findByRole('switch', { name: 'Toggle Dashboard : Servers' })).toHaveAttribute('aria-checked', 'true');

    fireEvent.click(screen.getByLabelText('JSON Schema'));
    const textarea = await screen.findByLabelText('JSON Schema Editor') as HTMLTextAreaElement;
    fireEvent.change(textarea, { target: { value: '{ broken json' } });
    fireEvent.click(await screen.findByRole('button', { name: /Save Changes/i }));
    expect(permsApi.updateRolePermissions).not.toHaveBeenCalled();
    expect(textarea.value).toBe('{ broken json');

    fireEvent.change(textarea, {
      target: {
        value: JSON.stringify({
          ...ministerResponse.folders[0].files[0].schema,
          permissions: 'oops',
        }),
      },
    });
    fireEvent.click(screen.getByLabelText('Visual RBAC'));
    expect(screen.queryByRole('switch', { name: 'Toggle 0' })).not.toBeInTheDocument();
  });

  it('renders Templates virtual folder, saves template edits, and bulk-applies to selected matching roles via ApplyTemplateConfirmModal', async () => {
    const ministerTemplatePerms = {
      ...samplePerms,
      'dashboard.embeds': { enabled: false },
    };
    const mockTemplates: PermissionTemplateDto[] = [
      {
        templateId: 'tpl_executive_director',
        name: 'Executive Director Profile',
        fileName: 'executive_director_profile.json',
        rankCode: 'R6',
        minRankWeight: 6,
        maxRankWeight: 6,
        excludedDesignations: [],
        permissions: samplePerms,
        labels: mockExplorerResponse.labels,
        version: 0,
        updatedBy: 'SYSTEM_SEED',
        updatedAt: '2026-12-02T12:00:00Z',
      },
      {
        templateId: 'tpl_minister',
        name: 'Minister Profile',
        fileName: 'minister_profile.json',
        rankCode: 'R5',
        minRankWeight: 5,
        maxRankWeight: 5,
        excludedDesignations: ['des_supreme', 'des_chancellory'],
        permissions: ministerTemplatePerms,
        labels: mockExplorerResponse.labels,
        version: 0,
        updatedBy: 'SYSTEM_SEED',
        updatedAt: '2026-12-02T12:00:00Z',
      },
    ];

    vi.mocked(permsApi.fetchPermissionTemplates).mockResolvedValueOnce({
      success: true,
      data: mockTemplates,
    });
    vi.mocked(permsApi.updatePermissionTemplate).mockResolvedValueOnce({
      success: true,
      data: {
        ...mockTemplates[1],
        permissions: samplePerms,
        version: 1,
        updatedBy: 'chief@rng.gg',
      },
    });
    vi.mocked(permsApi.fetchTemplateApplyTargets).mockResolvedValueOnce({
      success: true,
      data: [
        {
          roleId: 'des_tech:Minister',
          designationId: 'des_tech',
          designationName: 'Ministry of Tech',
          roleName: 'Minister',
          rankWeight: 5,
          rankCode: 'R5',
        },
        {
          roleId: 'des_finances:Minister',
          designationId: 'des_finances',
          designationName: 'Ministry of Finances',
          roleName: 'Minister',
          rankWeight: 5,
          rankCode: 'R5',
        },
      ],
    });
    vi.mocked(permsApi.applyPermissionTemplate).mockResolvedValueOnce({
      success: true,
      data: {
        templateId: 'tpl_minister',
        templateName: 'Minister Profile',
        updatedCount: 1,
        updatedRoleIds: ['des_tech:Minister'],
      },
    });

    renderWithToast(<PersonnelPermsCoordinator />);

    await waitFor(() => {
      expect(screen.getByText('Templates')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /Open designation folder Templates/i }));
    await waitFor(() => {
      expect(screen.getByText('minister_profile.json')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /Open role file minister_profile\.json/i }));

    const applyButton = await screen.findByRole('button', { name: 'Apply to Matching Roles' });
    expect(applyButton).toBeEnabled();

    fireEvent.click(screen.getByRole('switch', { name: 'Toggle Dashboard : Embeds' }));
    expect(applyButton).toBeDisabled();

    fireEvent.click(screen.getByRole('button', { name: /Save Changes/i }));
    await waitFor(() => {
      expect(permsApi.updatePermissionTemplate).toHaveBeenCalledWith(
        'tpl_minister',
        expect.objectContaining({
          'dashboard.embeds': { enabled: true },
        }),
        0,
        'mock-jwt-token'
      );
    });

    await waitFor(() => {
      expect(screen.getByRole('button', { name: 'Apply to Matching Roles' })).toBeEnabled();
    });
    fireEvent.click(screen.getByRole('button', { name: 'Apply to Matching Roles' }));

    await waitFor(() => {
      expect(screen.getByText('Apply Minister Profile')).toBeInTheDocument();
      expect(screen.getByLabelText('Ministry of Tech / Minister')).toBeChecked();
      expect(screen.getByLabelText('Ministry of Finances / Minister')).toBeChecked();
    });

    fireEvent.click(screen.getByLabelText('Ministry of Finances / Minister'));
    fireEvent.click(screen.getByRole('button', { name: 'Overwrite 1 Role' }));

    await waitFor(() => {
      expect(permsApi.applyPermissionTemplate).toHaveBeenCalledWith(
        'tpl_minister',
        ['des_tech:Minister'],
        'mock-jwt-token'
      );
      expect(permsApi.fetchPermsExplorer).toHaveBeenCalledTimes(2);
    });
  });

  it('loads a template into role draft via Load from template dropdown inside PermsBreadcrumbBar without auto-saving', async () => {
    const staffPerms = {
      ...samplePerms,
      'dashboard.whitelist': {
        enabled: false,
        staff: { enabled: false, fullAccess: false },
        roles: { enabled: false },
        perms: { enabled: false },
      },
    };
    const mockTemplates: PermissionTemplateDto[] = [
      {
        templateId: 'tpl_staff',
        name: 'Staff Profile',
        fileName: 'staff_profile.json',
        rankCode: 'R0-R3',
        minRankWeight: 0,
        maxRankWeight: 3,
        excludedDesignations: [],
        permissions: staffPerms,
        labels: mockExplorerResponse.labels,
        version: 0,
        updatedBy: 'SYSTEM_SEED',
        updatedAt: '2026-12-02T12:00:00Z',
      },
    ];

    vi.mocked(permsApi.fetchPermissionTemplates).mockResolvedValueOnce({
      success: true,
      data: mockTemplates,
    });

    renderWithToast(<PersonnelPermsCoordinator />);

    await waitFor(() => {
      expect(screen.getByText('Ministry of Tech')).toBeInTheDocument();
    });
    fireEvent.click(screen.getByRole('button', { name: /Open designation folder Ministry of Tech/i }));
    await waitFor(() => {
      expect(screen.getByText('Minister.json')).toBeInTheDocument();
    });
    fireEvent.click(screen.getByRole('button', { name: /Open role file Minister\.json/i }));

    const dropdownTrigger = await screen.findByRole('button', { name: /Load from template\.\.\./i });
    fireEvent.click(dropdownTrigger);
    fireEvent.click(await screen.findByRole('option', { name: 'Staff Profile (R0-R3)' }));

    expect(permsApi.updateRolePermissions).not.toHaveBeenCalled();
    expect(await screen.findByRole('button', { name: /Save Changes/i })).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Save Changes/i }));
    await waitFor(() => {
      expect(permsApi.updateRolePermissions).toHaveBeenCalledWith(
        'des_tech:Minister',
        expect.objectContaining({
          'dashboard.whitelist': expect.objectContaining({ enabled: false }),
        }),
        0,
        'mock-jwt-token'
      );
    });
  });
});
