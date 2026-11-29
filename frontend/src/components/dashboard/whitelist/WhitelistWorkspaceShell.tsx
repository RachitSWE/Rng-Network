import React from 'react';
import { ShieldCheck } from 'lucide-react';
import { WhitelistNavigationTabStrip } from './WhitelistNavigationTabStrip';

export interface WhitelistWorkspaceShellProps {
  children: React.ReactNode;
}

export const WhitelistWorkspaceShell: React.FC<WhitelistWorkspaceShellProps> = ({
  children,
}) => {
  return (
    <div className="flex flex-col gap-6 w-full max-w-7xl mx-auto">
      <div className="flex items-center gap-3">
        <div className="p-2.5 rounded-apple-md bg-brand-red/10 border border-brand-red/20 text-brand-red">
          <ShieldCheck size={24} />
        </div>
        <div>
          <h1 className="text-2xl md:text-3xl font-bold tracking-tight text-white">
            Whitelist Management
          </h1>
          <p className="text-xs md:text-sm text-zinc-400">
            Manage whitelisted personnel, dynamic role hierarchy, and granular permissions.
          </p>
        </div>
      </div>

      <WhitelistNavigationTabStrip />

      {children}
    </div>
  );
};
