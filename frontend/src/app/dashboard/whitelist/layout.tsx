import React from 'react';
import type { Metadata } from 'next';
import { WhitelistWorkspaceShell } from '@/components/dashboard/whitelist/WhitelistWorkspaceShell';

export const metadata: Metadata = {
  title: 'Whitelist Management | RNG Control Center',
  description: 'Manage whitelisted personnel, dynamic role hierarchy, and granular permissions.',
};

export default function WhitelistLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return <WhitelistWorkspaceShell>{children}</WhitelistWorkspaceShell>;
}
