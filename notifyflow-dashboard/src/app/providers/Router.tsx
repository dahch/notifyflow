import { createBrowserRouter } from 'react-router-dom';
import { Layout } from '@shared/ui/Layout';
import { DashboardPage } from '@pages/DashboardPage';
import { RulesPage } from '@pages/RulesPage';
import { ChannelsPage } from '@pages/ChannelsPage';
import { InboundSourcesPage } from '@pages/InboundSourcesPage';
import { LogsPage } from '@pages/LogsPage';

export const router = createBrowserRouter([
  {
    path: '/',
    element: <Layout />,
    children: [
      { index: true, element: <DashboardPage /> },
      { path: 'rules', element: <RulesPage /> },
      { path: 'channels', element: <ChannelsPage /> },
      { path: 'inbound-sources', element: <InboundSourcesPage /> },
      { path: 'logs', element: <LogsPage /> },
    ],
  },
]);
