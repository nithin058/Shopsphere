import { Injectable, inject, signal } from '@angular/core';
import { CartService } from '../../features/cart/cart';
import { Cart } from '../../features/cart/cart.model';
import { AuthService } from '../auth/auth.service';
import { tap } from 'rxjs';

/**
 * Shared cart state backed by authenticated /api/v1/me/cart.
 * Skips API calls for anonymous visitors, vendors, and admins.
 */
@Injectable({ providedIn: 'root' })
export class CartStateService {
  private readonly cartService = inject(CartService);
  private readonly auth = inject(AuthService);

  readonly itemCount = signal(0);
  readonly cartSubtotal = signal(0);
  readonly loaded = signal(false);

  refresh(): void {
    if (!this.auth.isAuthenticated() || !this.auth.isCustomer()) {
      this.reset();
      return;
    }
    this.cartService.getMyCart().subscribe({
      next: (cart) => this.syncFromCart(cart),
      error: () => {
        // Keep current count on transient failure
      }
    });
  }

  addItem(productId: number, quantity: number) {
    return this.cartService.addToMyCart({ productId, quantity }).pipe(
      tap((cart) => this.syncFromCart(cart))
    );
  }

  syncFromCart(cart: Cart | null): void {
    this.itemCount.set(cart?.totalItems ?? 0);
    this.cartSubtotal.set(cart?.subtotal ?? 0);
    this.loaded.set(true);
  }

  reset(): void {
    this.itemCount.set(0);
    this.cartSubtotal.set(0);
    this.loaded.set(false);
  }
}
