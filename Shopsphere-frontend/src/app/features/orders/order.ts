
import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';

import { Order, OrderPage } from './order.model';

@Injectable({
  providedIn: 'root'
})
export class OrderService {

  private http = inject(HttpClient);

  private readonly apiUrl = `${environment.apiUrl}/orders`;

getOrderHistory(
  userId: number,
  page = 0,
  size = 10
): Observable<OrderPage> {

  const params = new HttpParams()
    .set('page', page)
    .set('size', size);

  return this.http.get<OrderPage>(
    `${this.apiUrl}/user/${userId}`,
    { params }
  );
}

  getOrderDetails(
    orderId: number,
    userId: number
  ): Observable<Order> {

    return this.http.get<Order>(
      `${this.apiUrl}/${orderId}/user/${userId}`
    );
  }

  cancelOrder(
    orderId: number,
    userId: number
  ): Observable<Order> {

    return this.http.post<Order>(
      `${this.apiUrl}/${orderId}/user/${userId}/cancel`,
      {}
    );
  }

  // Authenticated customer self-service endpoints (/api/v1/me/orders)
  getMyOrders(page = 0, size = 10): Observable<OrderPage> {
    const params = new HttpParams()
      .set('page', page)
      .set('size', size);

    return this.http.get<OrderPage>(`${environment.apiUrl}/me/orders`, { params });
  }

  getMyOrderDetails(orderId: number): Observable<Order> {
    return this.http.get<Order>(`${environment.apiUrl}/me/orders/${orderId}`);
  }

  cancelMyOrder(orderId: number): Observable<Order> {
    return this.http.post<Order>(`${environment.apiUrl}/me/orders/${orderId}/cancel`, {});
  }
}
