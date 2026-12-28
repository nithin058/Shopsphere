
import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, shareReplay, tap } from 'rxjs';

import { environment } from '../../../environments/environment';
import {
  Vendor,
  VendorRequest,
  VendorStatusRequest
} from './vendor.model';

@Injectable({
  providedIn: 'root'
})
export class VendorService {

  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}/vendors`;

  private vendorsCache$: Observable<Vendor[]> | null = null;

  getAll(forceRefresh = false): Observable<Vendor[]> {
    if (forceRefresh || !this.vendorsCache$) {
      this.vendorsCache$ = this.http
        .get<Vendor[]>(this.apiUrl)
        .pipe(shareReplay(1));
    }
    return this.vendorsCache$;
  }

  invalidateCache(): void {
    this.vendorsCache$ = null;
  }

  getById(id: number): Observable<Vendor> {
    return this.http.get<Vendor>(`${this.apiUrl}/${id}`);
  }

  create(data: VendorRequest): Observable<Vendor> {
    return this.http.post<Vendor>(this.apiUrl, data).pipe(
      tap(() => this.invalidateCache())
    );
  }

  update(id: number, data: VendorRequest): Observable<Vendor> {
    return this.http.put<Vendor>(`${this.apiUrl}/${id}`, data).pipe(
      tap(() => this.invalidateCache())
    );
  }

  updateStatus(
    id: number,
    data: VendorStatusRequest
  ): Observable<Vendor> {
    return this.http.patch<Vendor>(
      `${this.apiUrl}/${id}/status`,
      data
    ).pipe(
      tap(() => this.invalidateCache())
    );
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`).pipe(
      tap(() => this.invalidateCache())
    );
  }
}
