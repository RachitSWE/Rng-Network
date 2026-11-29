'use client';

import React, { useEffect } from 'react';
import { useRouter } from 'next/navigation';
import { Lock } from 'lucide-react';
import { RngLoadingSpinner } from '@/components/common/feedback/RngLoadingSpinner';
import { useEffectivePermissions } from '@/components/dashboard/layout/EffectivePermissionsContext';

export const WhitelistLandingRedirect: React.FC = () => {
  const router = useRouter();
  const { loading, hasPermission } = useEffectivePermissions();

  const canStaff = hasPermission('dashboard', 'dashboard.whitelist', 'staff');
  const canRoles = hasPermission('dashboard', 'dashboard.whitelist', 'roles');
  const canPerms = hasPermission('dashboard', 'dashboard.whitelist', 'perms');

  useEffect(() => {
    if (loading) return;
    if (canStaff) {
      router.replace('/dashboard/whitelist/staff');
    } else if (canRoles) {
      router.replace('/dashboard/whitelist/roles');
    } else if (canPerms) {
      router.replace('/dashboard/whitelist/perms');
    }
  }, [loading, canStaff, canRoles, canPerms, router]);

  if (!loading && !canStaff && !canRoles && !canPerms) {
    return (
      <div className="p-8 rounded-apple-xl bg-zinc-900/70 border border-white/10 text-center max-w-lg mx-auto">
        <div className="w-14 h-14 rounded-apple-lg bg-brand-red/10 border border-brand-red/20 flex items-center justify-center mx-auto mb-4 text-brand-red">
          <Lock size={28} />
        </div>
        <h2 className="text-xl font-bold text-white mb-2">Access Restricted</h2>
        <p className="text-sm text-zinc-400 leading-relaxed">
          You do not have permission to access any Whitelist Control Center sections.
        </p>
      </div>
    );
  }

  return (
    <div className="flex items-center justify-center min-h-[40vh]">
      <RngLoadingSpinner size="lg" label="Routing to authorized Whitelist deck..." />
    </div>
  );
};
