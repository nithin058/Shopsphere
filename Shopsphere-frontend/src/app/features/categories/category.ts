
import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, shareReplay, tap } from 'rxjs';

import { environment } from '../../../environments/environment';
import { Category, CategoryRequest } from './category.model';

@Injectable({
  providedIn: 'root'
})
export class CategoryService {

  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}/categories`;

  private categoriesCache$: Observable<Category[]> | null = null;

  getAll(forceRefresh = false): Observable<Category[]> {
    if (forceRefresh || !this.categoriesCache$) {
      this.categoriesCache$ = this.http
        .get<Category[]>(this.apiUrl)
        .pipe(shareReplay(1));
    }
    return this.categoriesCache$;
  }

  invalidateCache(): void {
    this.categoriesCache$ = null;
  }

  getById(id: number): Observable<Category> {
    return this.http.get<Category>(`${this.apiUrl}/${id}`);
  }

  create(data: CategoryRequest): Observable<Category> {
    return this.http.post<Category>(this.apiUrl, data).pipe(
      tap(() => this.invalidateCache())
    );
  }

  update(
    id: number,
    data: CategoryRequest
  ): Observable<Category> {
    return this.http.put<Category>(
      `${this.apiUrl}/${id}`, data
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
