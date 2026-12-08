import React from 'react';
import type { Metadata } from 'next';

export const metadata: Metadata = {
  title: 'Role Hierarchy | RNG Control Center',
  description: 'Configure dynamic ministry designations, ranks, and organizational hierarchy matrix.',
};

export default function WhitelistRolesLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return <>{children}</>;
}
