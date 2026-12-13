import { Center } from '@mantine/core';
import { LoadingState } from './components/States';
import { useEffect, useState } from 'react';
import { Navigate, Outlet, RouterProvider, createBrowserRouter } from 'react-router';
import { refreshSession } from './api/client';
import { hasAnyRole, useSession } from './auth/useSession';
import { CodeFormatsPage } from './codeformat/CodeFormatsPage';
import { ProfitPage } from './costing/ProfitPage';
import { PurchaseProfitPage } from './costing/PurchaseProfitPage';
import { GreenBeanLotDetailPage } from './greenbean/GreenBeanLotDetailPage';
import { ReconciliationPage } from './inventory/ReconciliationPage';
import { GreenBeanLotsPage } from './greenbean/GreenBeanLotsPage';
import { AppLayout } from './layout/AppLayout';
import { ChangePasswordPage } from './pages/ChangePasswordPage';
import { LoginPage } from './pages/LoginPage';
import { ProcessingBatchDetailPage } from './processing/ProcessingBatchDetailPage';
import { ProcessingBatchesPage } from './processing/ProcessingBatchesPage';
import { MasterDataPage } from './procurement/MasterDataPage';
import { PurchasesPage } from './procurement/PurchasesPage';
import { RoastableLotsPage } from './roasting/RoastableLotsPage';
import { RoastingBatchDetailPage } from './roasting/RoastingBatchDetailPage';
import { RoastingBatchesPage } from './roasting/RoastingBatchesPage';
import { FarmTracePage, PurchaseTracePage } from './traceability/ForwardTracePage';
import { PackagingPage } from './sales/PackagingPage';
import { OrdersPage } from './sales/OrdersPage';
import { PosPage } from './sales/PosPage';
import { SaleReceiptPage } from './sales/SaleReceiptPage';
import { InvoicePage } from './sales/InvoicePage';
import { BusinessProfilePage } from './settings/BusinessProfilePage';
import { SalesPage } from './sales/SalesPage';
import { ProductsPage } from './sales/ProductsPage';
import { UsersPage } from './users/UsersPage';

function RequireSession() {
  const session = useSession();
  return session ? <Outlet /> : <Navigate to="/login" replace />;
}

function Home() {
  const session = useSession();
  if (hasAnyRole(session, 'OWNER', 'PROCESSING_OPERATOR')) return <Navigate to="/processing-batches" replace />;
  if (hasAnyRole(session, 'ROASTING_OPERATOR')) return <Navigate to="/roastable-lots" replace />;
  if (hasAnyRole(session, 'CASHIER')) return <Navigate to="/pos" replace />;
  return <Navigate to="/change-password" replace />;
}

const router = createBrowserRouter([
  { path: '/login', element: <LoginPage /> },
  {
    element: <RequireSession />,
    children: [
      {
        element: <AppLayout />,
        children: [
          { index: true, element: <Home /> },
          { path: 'processing-batches', element: <ProcessingBatchesPage /> },
          { path: 'processing-batches/:id', element: <ProcessingBatchDetailPage /> },
          { path: 'master-data', element: <MasterDataPage /> },
          { path: 'purchases', element: <PurchasesPage /> },
          { path: 'green-bean-lots', element: <GreenBeanLotsPage /> },
          { path: 'green-bean-lots/:id', element: <GreenBeanLotDetailPage /> },
          { path: 'traceability/purchases/:id', element: <PurchaseTracePage /> },
          { path: 'traceability/farms/:id', element: <FarmTracePage /> },
          { path: 'reconciliation', element: <ReconciliationPage /> },
          { path: 'users', element: <UsersPage /> },
          { path: 'code-formats', element: <CodeFormatsPage /> },
          { path: 'products', element: <ProductsPage /> },
          { path: 'profit', element: <ProfitPage /> },
          { path: 'profit/purchases/:id', element: <PurchaseProfitPage /> },
          { path: 'packaging-runs', element: <PackagingPage /> },
          { path: 'pos', element: <PosPage /> },
          { path: 'sales', element: <SalesPage /> },
          { path: 'orders', element: <OrdersPage /> },
          { path: 'sales/:id', element: <SaleReceiptPage /> },
          { path: 'sales/:id/invoice', element: <InvoicePage /> },
          { path: 'business-profile', element: <BusinessProfilePage /> },
          { path: 'roastable-lots', element: <RoastableLotsPage /> },
          { path: 'roasting-batches', element: <RoastingBatchesPage /> },
          { path: 'roasting-batches/:id', element: <RoastingBatchDetailPage /> },
          { path: 'change-password', element: <ChangePasswordPage /> },
          { path: '*', element: <Navigate to="/" replace /> },
        ],
      },
    ],
  },
]);

// A reload loses the in-memory access token; the HttpOnly refresh cookie restores the session once at start-up.
export function App() {
  const [restoring, setRestoring] = useState(true);
  useEffect(() => {
    void refreshSession().finally(() => setRestoring(false));
  }, []);

  if (restoring) {
    return (
      <Center h="100vh">
        <LoadingState label="Memeriksa sesi…" />
      </Center>
    );
  }
  return <RouterProvider router={router} />;
}
