import { Component, OnInit, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { finalize } from 'rxjs';

import { CartService } from '../cart/cart';
import { Cart } from '../cart/cart.model';

import { CheckoutService } from './checkout.service';
import {
  CheckoutRequest,
  CheckoutResponse
} from './checkout.model';

@Component({
  selector: 'app-checkout',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './checkout.html',
  styleUrl: './checkout.scss'
})
export class CheckoutComponent implements OnInit {

  private cartService = inject(CartService);
  private checkoutService = inject(CheckoutService);
  private router = inject(Router);
  private cdr = inject(ChangeDetectorRef);

  cart: Cart | null = null;

  loading = false;
  submitting = false;

  successMessage = '';
  errorMessage = '';

  // Retain the same key if the customer retries this checkout.
  private idempotencyKey = crypto.randomUUID();

  checkoutRequest: CheckoutRequest = {
    shippingName: '',
    shippingPhone: '',
    shippingAddress: '',
    shippingCity: '',
    shippingPostalCode: ''
  };

  ngOnInit(): void {
    this.loadCart();
  }

  loadCart(): void {

    this.loading = true;

    this.cartService.getMyCart()
      .pipe(
        finalize(() => {
          this.loading = false;
          this.cdr.markForCheck();
        })
      )
      .subscribe({

        next: (response: Cart) => {
          this.cart = response;
          this.cdr.markForCheck();
        },

        error: (error: HttpErrorResponse) => {
          this.showError(error);
          this.cdr.markForCheck();
        }

      });
  }

  placeOrder(): void {

    this.clearMessages();

    if (!this.cart || this.cart.items.length === 0) {
      this.errorMessage = 'Your cart is empty.';
      return;
    }

    if (this.submitting) {
      return;
    }

    this.submitting = true;

    this.checkoutService.checkoutMyCart(
      this.checkoutRequest,
      this.idempotencyKey
    )
    .pipe(
      finalize(() => {
        this.submitting = false;
      })
    )
    .subscribe({

      next: (response: CheckoutResponse) => {

        this.successMessage =
          `Order ${response.orderNumber} placed successfully.`;

        console.log('Checkout successful:', response);

        this.router.navigate(['/orders']);
      },

      error: (error: HttpErrorResponse) => {
        this.showError(error);
        this.cdr.markForCheck();
      }

    });
  }

  goBackToCart(): void {
    this.router.navigate(['/cart']);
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
      'Checkout failed. Please try again.';
  }
}