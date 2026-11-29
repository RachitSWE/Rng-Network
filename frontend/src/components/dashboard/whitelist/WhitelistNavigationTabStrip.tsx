'use client';

import React from 'react';
import { ShieldCheck, Layers, KeyRound } from 'lucide-react';
import { TabStrip, TabItem } from '@/components/common';
import { useEffectivePermissions } from '@/components/dashboard/layout/EffectivePermissionsContext';

const WHITELIST_TABS: TabItem[] = [
  {
    id: 'staff',
    label: 'Staff',
    href: '/dashboard/whitelist/staff',
    icon: ShieldCheck,
  },
  {
    id: 'roles',
    label: 'Role Hierarchy',
    href: '/dashboard/whitelist/roles',
    icon: Layers,
  },
  {
    id: 'perms',
    label: 'Permission Management',
    href: '/dashboard/whitelist/perms',
    icon: KeyRound,
  },
];

export interface WhitelistNavigationTabStripProps {
  className?: string;
}

export const WhitelistNavigationTabStrip: React.FC<WhitelistNavigationTabStripProps> = ({
  className = '',
}) => {
  const { hasPermission } = useEffectivePermissions();

  const visibleTabs = WHITELIST_TABS.filter((tab) => {
    if (tab.id === 'staff') {
      return hasPermission('dashboard', 'dashboard.whitelist', 'staff');
    }
    if (tab.id === 'roles') {
      return hasPermission('dashboard', 'dashboard.whitelist', 'roles');
    }
    if (tab.id === 'perms') {
      return hasPermission('dashboard', 'dashboard.whitelist', 'perms');
    }
    return true;
  });

  return (
    <TabStrip
      tabs={visibleTabs}
      layoutId="whitelistActiveTabIndicator"
      ariaLabel="Whitelist workspace tabs"
      className={className}
    />
  );
};
