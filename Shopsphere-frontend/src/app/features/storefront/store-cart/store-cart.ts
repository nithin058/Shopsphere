import { Component, OnInit, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { CartService } from '../../cart/cart';
import { Cart, CartItem } from '../../cart/cart.model';
import { ProductService } from '../../products/product';
import { CartStateService } from '../../../core/services/cart-state.service';
import { optimizeCloudinaryUrl } from '../../../shared/utils/cloudinary-url';
import { formatInr } from '../../../shared/utils/status-badge';

@Component({
  selector: 'app-store-cart',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <div class="sf-container">
      <div class="ss-page-head">
        <div>
          <h1>Shopping Cart</h1>
          <p>Demo Customer: Aarav Sharma (User #1)</p>
        </div>
        <a routerLink="/shop" class="ss-btn ss-btn-secondary ss-btn-sm">← Continue Shopping</a>
      </div>

      @if (message) {
        <div class="ss-alert" [class.ss-alert-success]="!isError" [class.ss-alert-error]="isError">{{ message }}</div>
      }

      @if (loading) {
        <div class="ss-skeleton" style="height: 260px;"></div>
      } @else if (!cart || cart.items.length === 0) {
        <div class="ss-card ss-empty">
          <h3>Your cart is empty</h3>
          <p>Explore our catalog and add items to get started.</p>
          <a routerLink="/shop" class="ss-btn ss-btn-primary">Start Shopping</a>
        </div>
      } @else {
        <div class="cart-layout">
          <div class="ss-card cart-items-card">
            @for (item of cart.items; track item.id) {
              <div class="cart-row">
                <a [routerLink]="['/products', item.productId]" class="cart-thumb">
                  @if (thumbnails[item.productId]) {
                    <img [src]="optImg(thumbnails[item.productId], 150)" [alt]="item.productName" width="76" height="76" loading="lazy" />
                  } @else {
                    <span>No Img</span>
                  }
                </a>
                <div class="cart-info">
                  <a [routerLink]="['/products', item.productId]" class="cart-title">{{ item.productName }}</a>
                  <small>SKU: {{ item.sku }} · Unit: {{ formatInr(item.unitPrice) }}</small>
                </div>
                <div class="cart-qty">
                  <button type="button" [disabled]="saving || item.quantity <= 1" (click)="updateQty(item, item.quantity - 1)">−</button>
                  <span>{{ item.quantity }}</span>
                  <button type="button" [disabled]="saving" (click)="updateQty(item, item.quantity + 1)">+</button>
                </div>
                <div class="cart-line-total">{{ formatInr(item.lineTotal) }}</div>
                <button type="button" class="ss-btn ss-btn-ghost ss-btn-sm cart-rm" [disabled]="saving" (click)="removeItem(item.id)">Remove</button>
              </div>
            }
            <div class="cart-foot-actions">
              <button type="button" class="ss-btn ss-btn-ghost ss-btn-sm" [disabled]="saving" (click)="clearCart()">Clear Cart</button>
            </div>
          </div>

          <aside class="ss-card cart-summary">
            <h3>Order Summary</h3>
            <div class="sum-row"><span>Total Items</span><strong>{{ cart.totalItems }}</strong></div>
            <div class="sum-row"><span>Subtotal</span><strong>{{ formatInr(cart.subtotal) }}</strong></div>
            <div class="sum-row sum-muted"><span>Shipping & Tax</span><span>Calculated by policy (₹0)</span></div>
            <div class="sum-divider"></div>
            <div class="sum-row sum-total"><span>Grand Total</span><strong>{{ formatInr(cart.subtotal) }}</strong></div>
            <a routerLink="/checkout" class="ss-btn ss-btn-primary" style="width: 100%; margin-top: 14px;">Proceed to Checkout →</a>
          </aside>
        </div>
      }
    </div>
  `,
  styles: [`
    .sf-container { max-width: 1280px; margin: 0 auto; padding: 28px 20px; }
    .cart-layout { display: grid; grid-template-columns: 1fr 340px; gap: 24px; align-items: start; }
    .cart-items-card { padding: 8px 20px; }
    .cart-row { display: grid; grid-template-columns: 80px 1fr auto auto auto; gap: 16px; align-items: center; padding: 16px 0; border-bottom: 1px solid var(--ss-border); }
    .cart-row:last-of-type { border-bottom: none; }
    .cart-thumb { width: 78px; height: 78px; background: #fff; border: 1px solid var(--ss-border); border-radius: 10px; display: flex; align-items: center; justify-content: center; padding: 4px; font-size: 11px; color: var(--ss-text-muted); }
    .cart-thumb img { max-height: 68px; width: auto; object-fit: contain; }
    .cart-info { display: flex; flex-direction: column; gap: 4px; }
    .cart-title { font-weight: 600; font-size: 15px; color: var(--ss-text); text-decoration: none; }
    .cart-title:hover { color: var(--ss-primary); }
    .cart-info small { color: var(--ss-text-muted); font-size: 12px; }
    .cart-qty { display: inline-flex; align-items: center; border: 1px solid var(--ss-border-strong); border-radius: 8px; overflow: hidden; }
    .cart-qty button { width: 32px; height: 32px; border: none; background: #f8fafc; cursor: pointer; font-size: 16px; }
    .cart-qty span { min-width: 34px; text-align: center; font-weight: 600; font-size: 14px; }
    .cart-line-total { font-weight: 700; font-size: 15px; color: var(--ss-text); min-width: 96px; text-align: right; }
    .cart-rm { color: var(--ss-danger); }
    .cart-foot-actions { padding: 12px 0; display: flex; justify-content: flex-end; border-top: 1px solid var(--ss-border); }

    .cart-summary { padding: 22px; position: sticky; top: 88px; }
    .cart-summary h3 { font-size: 18px; margin-bottom: 16px; }
    .sum-row { display: flex; justify-content: space-between; font-size: 14px; margin-bottom: 10px; }
    .sum-muted { color: var(--ss-text-muted); font-size: 12px; }
    .sum-divider { height: 1px; background: var(--ss-border); margin: 14px 0; }
    .sum-total { font-size: 18px; font-weight: 700; color: var(--ss-text); }

    @media (max-width: 900px) {
      .cart-layout { grid-template-columns: 1fr; }
      .cart-row { grid-template-columns: 72px 1fr; gap: 10px; }
      .cart-line-total { text-align: left; }
    }
  `]
})
export class StoreCartComponent implements OnInit {
  private readonly cartService = inject(CartService);
  private readonly cartState = inject(CartStateService);
  private readonly productService = inject(ProductService);
  private readonly cdr = inject(ChangeDetectorRef);

  cart: Cart | null = null;
  thumbnails: Record<number, string> = {};
  loading = true;
  saving = false;
  message = '';
  isError = false;
  readonly formatInr = formatInr;

  ngOnInit(): void {
    this.loadCart();
  }

  loadCart(): void {
    this.loading = true;
    this.cartService.getMyCart().subscribe({
      next: (cart) => {
        this.applyCart(cart);
        this.loading = false;
        const ids = cart.items.map(i => i.productId);
        if (ids.length > 0) {
          this.productService.getProductThumbnails(ids).subscribe({
            next: (thumbs) => {
              const m: Record<number, string> = {};
              thumbs.forEach(t => m[t.productId] = t.imageUrl);
              this.thumbnails = m;
              this.cdr.markForCheck();
            }
          });
        }
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.loading = false;
        this.showError(err);
      }
    });
  }

  updateQty(item: CartItem, qty: number): void {
    if (qty < 1) return;
    this.saving = true;
    this.message = '';
    this.cartService.updateMyCartItem(item.id, { quantity: qty }).subscribe({
      next: (cart) => {
        this.applyCart(cart);
        this.saving = false;
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.saving = false;
        this.showError(err);
      }
    });
  }

  removeItem(itemId: number): void {
    this.saving = true;
    this.message = '';
    this.cartService.removeMyCartItem(itemId).subscribe({
      next: (cart) => {
        this.applyCart(cart);
        this.saving = false;
        this.isError = false;
        this.message = 'Item removed from cart.';
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.saving = false;
        this.showError(err);
      }
    });
  }

  clearCart(): void {
    this.saving = true;
    this.cartService.clearMyCart().subscribe({
      next: () => {
        this.saving = false;
        this.isError = false;
        this.message = 'Cart cleared.';
        this.loadCart();
      },
      error: (err) => {
        this.saving = false;
        this.showError(err);
      }
    });
  }

  optImg(url: string, size: number): string {
    return optimizeCloudinaryUrl(url, size, size);
  }

  private applyCart(cart: Cart): void {
    this.cart = cart;
    this.cartState.syncFromCart(cart);
  }

  private showError(err: any): void {
    this.isError = true;
    this.message = err.error?.detail || err.error?.message || 'Unable to update cart.';
    this.cdr.markForCheck();
  }
}
