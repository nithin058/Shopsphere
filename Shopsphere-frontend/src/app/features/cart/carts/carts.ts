
import { Component, OnInit, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { CartService } from '../cart';

import {
  Cart,
  CartItem,
  ProductOption
} from '../cart.model';

@Component({
  selector: 'app-cart',
  standalone: true,
  imports: [CommonModule, FormsModule,RouterLink],
  templateUrl: './carts.html',
  styleUrl: './carts.scss'
})
export class CartComponent implements OnInit {

  private cartService = inject(CartService);
  private cdr = inject(ChangeDetectorRef);

  products: ProductOption[] = [];

  cart: Cart | null = null;

  selectedProductId: number | null = null;

  addQuantity = 1;

  loading = false;
  saving = false;

  successMessage = '';
  errorMessage = '';

  ngOnInit(): void {
    this.loadProducts();
    this.loadCart();
  }

  loadProducts(): void {

    this.cartService.getProducts().subscribe({

      next: (response) => {
        this.products = response.content;
        this.cdr.markForCheck();
      },

      error: (error: HttpErrorResponse) => {
        this.showError(error);
        this.cdr.markForCheck();
      }

    });
  }

  loadCart(): void {

    this.loading = true;

    this.cartService.getMyCart().subscribe({

      next: (response) => {
        this.cart = response;
        this.loading = false;
        this.cdr.markForCheck();
      },

      error: (error: HttpErrorResponse) => {
        this.showError(error);
        this.loading = false;
        this.cdr.markForCheck();
      }

    });
  }

  addToCart(): void {

    this.clearMessages();

    if (this.selectedProductId === null) {
      this.errorMessage = 'Please select a product.';
      return;
    }

    if (
      !Number.isInteger(this.addQuantity) ||
      this.addQuantity <= 0
    ) {
      this.errorMessage = 'Enter a valid quantity.';
      return;
    }

    this.saving = true;

    this.cartService.addToMyCart({
      productId: this.selectedProductId,
      quantity: this.addQuantity
    }).subscribe({

      next: (response) => {
        this.setCart(response);
        this.successMessage = 'Product added to cart successfully.';
        this.addQuantity = 1;
        this.saving = false;
      },

      error: (error: HttpErrorResponse) => {
        this.showError(error);
        this.saving = false;
      }

    });
  }

  updateQuantity(item: CartItem): void {

    this.clearMessages();

    if (
      !Number.isInteger(item.quantity) ||
      item.quantity <= 0
    ) {
      this.errorMessage = 'Quantity must be a positive integer.';
      return;
    }

    this.saving = true;

    this.cartService.updateMyCartItem(
      item.id,
      { quantity: item.quantity }
    ).subscribe({

      next: (response) => {
        this.setCart(response);
        this.successMessage = 'Cart quantity updated.';
        this.saving = false;
      },

      error: (error: HttpErrorResponse) => {
        this.showError(error);
        this.saving = false;
        this.loadCart();
      }

    });
  }

  removeItem(itemId: number): void {

    this.clearMessages();
    this.saving = true;

    this.cartService.removeMyCartItem(
      itemId
    ).subscribe({

      next: (response) => {
        this.setCart(response);
        this.successMessage = 'Product removed from cart.';
        this.saving = false;
      },

      error: (error: HttpErrorResponse) => {
        this.showError(error);
        this.saving = false;
      }

    });
  }

  clearCart(): void {

    if (!this.cart || this.cart.items.length === 0) {
      return;
    }

    this.clearMessages();
    this.saving = true;

    this.cartService.clearMyCart().subscribe({

      next: () => {
        this.loadCart();
        this.successMessage = 'Cart cleared successfully.';
        this.saving = false;
      },

      error: (error: HttpErrorResponse) => {
        this.showError(error);
        this.saving = false;
      }

    });
  }

  private setCart(response: Cart): void {
    this.cart = response;
    this.cdr.markForCheck();
  }

  private clearMessages(): void {
    this.successMessage = '';
    this.errorMessage = '';
  }

  private showError(error: HttpErrorResponse): void {

    this.errorMessage =
      error.error?.detail ||
      error.error?.message ||
      error.message ||
      'Something went wrong.';
    this.cdr.markForCheck();
  }
}
