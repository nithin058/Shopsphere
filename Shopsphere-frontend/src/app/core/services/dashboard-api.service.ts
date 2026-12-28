import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { OrderItem, OrderStatus, PaymentStatus, VendorOrderStatus } from '../../features/orders/order.model';

export interface StatusCount {
  status: string;
  count: number;
}

export interface CategoryProductCount {
  categoryId: number;
  categoryName: string;
  productCount: number;
}

export interface MonthlyMetric {
  month: string;
  orderCount: number;
  revenue: number;
}

export interface TopProductMetric {
  productId: number;
  productName: string;
  sku: string;
  totalQuantity: number;
  totalRevenue: number;
}

export interface VendorPerformanceMetric {
  vendorId: number;
  businessName: string;
  productCount: number;
  orderCount: number;
  totalSales: number;
}

export interface VendorOrderDetail {
  vendorOrderId: number;
  orderId: number;
  orderNumber: string;
  vendorId: number;
  vendorName: string;
  customerName: string;
  subtotal: number;
  status: VendorOrderStatus;
  parentOrderStatus: OrderStatus;
  createdAt: string;
  items: OrderItem[];
}

export interface AdminOrderSummary {
  orderId: number;
  orderNumber: string;
  userId: number;
  customerName: string;
  customerEmail: string;
  subtotal: number;
  totalAmount: number;
  orderStatus: OrderStatus;
  paymentStatus: PaymentStatus;
  shippingCity: string;
  vendorOrderCount: number;
  createdAt: string;
  vendorOrders: VendorOrderDetail[];
}

export interface AdminOrderPage {
  content: AdminOrderSummary[];
  page: {
    size: number;
    number: number;
    totalElements: number;
    totalPages: number;
  };
}

export interface AdminDashboard {
  totalProducts: number;
  activeProducts: number;
  totalCategories: number;
  totalVendors: number;
  activeVendors: number;
  totalCustomers: number;
  totalOrders: number;
  pendingOrders: number;
  lowStockProducts: number;
  outOfStockProducts: number;
  totalRevenue: number;
  ordersByStatus: StatusCount[];
  productsByCategory: CategoryProductCount[];
  monthlyOrders: MonthlyMetric[];
  topSellingProducts: TopProductMetric[];
  vendorPerformance: VendorPerformanceMetric[];
  recentOrders: AdminOrderSummary[];
}

export interface VendorDashboard {
  vendorId: number;
  businessName: string;
  totalProducts: number;
  activeProducts: number;
  lowStockProducts: number;
  outOfStockProducts: number;
  totalOrders: number;
  pendingOrders: number;
  totalSales: number;
  ordersByStatus: StatusCount[];
  monthlySales: MonthlyMetric[];
  topSellingProducts: TopProductMetric[];
  recentOrders: VendorOrderDetail[];
}

export interface CustomerSummary {
  id: number;
  fullName: string;
  email: string;
  role: 'CUSTOMER' | 'ADMIN';
  active: boolean;
  orderCount: number;
  totalSpent: number;
  createdAt: string;
}

export interface BestSellerProduct {
  id: number;
  vendorId: number;
  vendorName: string;
  categoryId: number;
  categoryName: string;
  name: string;
  sku: string;
  description: string;
  price: number;
  status: string;
  totalSold: number;
  imageUrl: string | null;
}

export interface InventorySummary {
  id: number;
  productId: number;
  productName: string;
  sku: string;
  vendorId: number;
  vendorName: string;
  categoryId: number;
  categoryName: string;
  productStatus: string;
  availableQuantity: number;
  lowStockThreshold: number;
  lowStock: boolean;
  outOfStock: boolean;
  updatedAt: string;
}

@Injectable({ providedIn: 'root' })
export class DashboardApiService {
  private readonly http = inject(HttpClient);
  private readonly base = environment.apiUrl;

  getAdminDashboard(): Observable<AdminDashboard> {
    return this.http.get<AdminDashboard>(`${this.base}/admin/dashboard`);
  }

  getAdminOrders(page = 0, size = 20, status = '', search = ''): Observable<AdminOrderPage> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (status) params = params.set('status', status);
    if (search.trim()) params = params.set('search', search.trim());
    return this.http.get<AdminOrderPage>(`${this.base}/admin/orders`, { params });
  }

  updateOrderStatus(orderId: number, status: OrderStatus): Observable<AdminOrderSummary> {
    return this.http.patch<AdminOrderSummary>(
      `${this.base}/admin/orders/${orderId}/status`,
      { status }
    );
  }

  getCustomers(search = ''): Observable<CustomerSummary[]> {
    let params = new HttpParams();
    if (search.trim()) params = params.set('search', search.trim());
    return this.http.get<CustomerSummary[]>(`${this.base}/users`, { params });
  }

  getVendorDashboard(vendorId: number): Observable<VendorDashboard> {
    return this.http.get<VendorDashboard>(`${this.base}/vendors/${vendorId}/dashboard`);
  }

  getVendorOrders(vendorId: number, status = ''): Observable<VendorOrderDetail[]> {
    let params = new HttpParams();
    if (status) params = params.set('status', status);
    return this.http.get<VendorOrderDetail[]>(`${this.base}/vendors/${vendorId}/orders`, { params });
  }

  updateVendorOrderStatus(
    vendorId: number,
    vendorOrderId: number,
    status: VendorOrderStatus
  ): Observable<VendorOrderDetail> {
    return this.http.patch<VendorOrderDetail>(
      `${this.base}/vendors/${vendorId}/orders/${vendorOrderId}/status`,
      { status }
    );
  }

  getInventoryList(vendorId?: number, filter: string = 'ALL'): Observable<InventorySummary[]> {
    let params = new HttpParams().set('filter', filter);
    if (vendorId != null) params = params.set('vendorId', vendorId);
    return this.http.get<InventorySummary[]>(`${this.base}/inventory`, { params });
  }

  getBestSellers(limit = 8): Observable<BestSellerProduct[]> {
    const params = new HttpParams().set('limit', limit);
    return this.http.get<BestSellerProduct[]>(`${this.base}/products/best-sellers`, { params });
  }
}
