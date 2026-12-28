import { Routes } from '@angular/router';
import { roleGuard } from './core/auth/auth.guard';

export const routes: Routes = [
  // Customer Storefront
  {
    path: '',
    loadComponent: () =>
      import('./layouts/storefront-layout/storefront-layout')
        .then(m => m.StorefrontLayoutComponent),
    children: [
      {
        path: '',
        loadComponent: () =>
          import('./features/storefront/home/home')
            .then(m => m.StorefrontHomeComponent)
      },
      {
        path: 'shop',
        loadComponent: () =>
          import('./features/storefront/product-list/product-list')
            .then(m => m.ProductListComponent)
      },
      {
        path: 'products/:id',
        loadComponent: () =>
          import('./features/storefront/product-details/product-details')
            .then(m => m.ProductDetailsComponent)
      },
      {
        path: 'categories',
        loadComponent: () =>
          import('./features/storefront/browse-categories/browse-categories')
            .then(m => m.BrowseCategoriesComponent)
      },
      {
        path: 'login',
        loadComponent: () =>
          import('./features/auth/login/login')
            .then(m => m.LoginComponent)
      },
      {
        path: 'register',
        loadComponent: () =>
          import('./features/auth/register/register')
            .then(m => m.RegisterComponent)
      },
      {
        path: 'forgot-password',
        loadComponent: () =>
          import('./features/auth/forgot-password/forgot-password')
            .then(m => m.ForgotPasswordComponent)
      },
      {
        path: 'auth/callback',
        loadComponent: () =>
          import('./features/auth/oauth-callback/oauth-callback')
            .then(m => m.OAuthCallbackComponent)
      },
      {
        path: 'cart',
        canActivate: [roleGuard('CUSTOMER')],
        loadComponent: () =>
          import('./features/storefront/store-cart/store-cart')
            .then(m => m.StoreCartComponent)
      },
      {
        path: 'checkout',
        canActivate: [roleGuard('CUSTOMER')],
        loadComponent: () =>
          import('./features/checkout/checkout')
            .then(m => m.CheckoutComponent)
      },
      {
        path: 'orders',
        canActivate: [roleGuard('CUSTOMER')],
        loadComponent: () =>
          import('./features/orders/orders/orders')
            .then(m => m.OrdersComponent)
      }
    ]
  },

  // Admin Dashboard (ADMIN only)
  {
    path: 'admin',
    canActivate: [roleGuard('ADMIN')],
    loadComponent: () =>
      import('./layouts/admin-layout/admin-layout')
        .then(m => m.AdminLayoutComponent),
    children: [
      { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
      {
        path: 'dashboard',
        loadComponent: () =>
          import('./features/admin/dashboard/admin-dashboard')
            .then(m => m.AdminDashboardComponent)
      },
      {
        path: 'products',
        loadComponent: () =>
          import('./features/products/products/products')
            .then(m => m.ProductsComponent)
      },
      {
        path: 'categories',
        loadComponent: () =>
          import('./features/categories/categories/categories')
            .then(m => m.CategoriesComponent)
      },
      {
        path: 'vendors',
        loadComponent: () =>
          import('./features/vendors/vendors/vendors')
            .then(m => m.VendorsComponent)
      },
      {
        path: 'customers',
        loadComponent: () =>
          import('./features/admin/customers/admin-customers')
            .then(m => m.AdminCustomersComponent)
      },
      {
        path: 'orders',
        loadComponent: () =>
          import('./features/admin/orders/admin-orders')
            .then(m => m.AdminOrdersComponent)
      },
      {
        path: 'inventory',
        loadComponent: () =>
          import('./features/admin/inventory/admin-inventory')
            .then(m => m.AdminInventoryComponent)
      },
      {
        path: 'analytics',
        loadComponent: () =>
          import('./features/admin/analytics/admin-analytics')
            .then(m => m.AdminAnalyticsComponent)
      }
    ]
  },

  // Vendor Dashboard (VENDOR or ADMIN)
  {
    path: 'vendor',
    canActivate: [roleGuard('VENDOR', 'ADMIN')],
    loadComponent: () =>
      import('./layouts/vendor-layout/vendor-layout')
        .then(m => m.VendorLayoutComponent),
    children: [
      { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
      {
        path: 'dashboard',
        loadComponent: () =>
          import('./features/vendor/dashboard/vendor-dashboard')
            .then(m => m.VendorDashboardComponent)
      },
      {
        path: 'products',
        loadComponent: () =>
          import('./features/vendor/products/vendor-products')
            .then(m => m.VendorProductsComponent)
      },
      {
        path: 'inventory',
        loadComponent: () =>
          import('./features/vendor/inventory/vendor-inventory')
            .then(m => m.VendorInventoryComponent)
      },
      {
        path: 'orders',
        loadComponent: () =>
          import('./features/vendor/orders/vendor-orders')
            .then(m => m.VendorOrdersComponent)
      },
      {
        path: 'sales',
        loadComponent: () =>
          import('./features/vendor/sales/vendor-sales')
            .then(m => m.VendorSalesComponent)
      },
      {
        path: 'profile',
        loadComponent: () =>
          import('./features/vendor/profile/vendor-profile')
            .then(m => m.VendorProfileComponent)
      }
    ]
  },

  // Legacy route redirects for convenience
  { path: 'products', redirectTo: '/shop', pathMatch: 'full' },
  { path: 'vendors', redirectTo: '/admin/vendors', pathMatch: 'full' },
  { path: 'inventory', redirectTo: '/admin/inventory', pathMatch: 'full' },

  { path: '**', redirectTo: '' }
];
