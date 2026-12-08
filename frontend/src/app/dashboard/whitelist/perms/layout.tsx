import React from 'react';
import type { Metadata } from 'next';

export const metadata: Metadata = {
  title: 'Permission Management | RNG Control Center',
  description: 'Manage role permissions across dashboard routes and managed Discord servers.',
};

export default function WhitelistPermsLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return <>{children}</>;
}
