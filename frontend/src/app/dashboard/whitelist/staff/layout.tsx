import React from 'react';
import type { Metadata } from 'next';

export const metadata: Metadata = {
  title: 'Staff Whitelist | RNG Control Center',
  description: 'Manage whitelisted personnel credentials, ministry clearances, and rank weights.',
};

export default function WhitelistStaffLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return <>{children}</>;
}
