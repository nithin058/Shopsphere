
import { Component, OnInit, OnDestroy, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';

import {
  Subject,
  Subscription,
  debounceTime,
  distinctUntilChanged,
  forkJoin,
  finalize
} from 'rxjs';
import { optimizeCloudinaryUrl } from '../../../shared/utils/cloudinary-url';

import {
  FormBuilder,
  FormsModule,
  ReactiveFormsModule,
  Validators
} from '@angular/forms';

import { ProductService } from '../product';

import {
  Product,
  ProductRequest,
  ProductStatus,
  ProductPage,
  ProductImage,
  ProductThumbnailResponse
} from '../product.model';

import { VendorService } from '../../vendors/vendor';
import { CategoryService } from '../../categories/category';

interface VendorOption {
  id: number;
  businessName: string;
}

interface CategoryOption {
  id: number;
  name: string;
}

@Component({
  selector: 'app-products',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, FormsModule],
  templateUrl: './products.html',
  styleUrl: './products.scss'
})
export class ProductsComponent implements OnInit, OnDestroy {

  productImageUrls: Record<number, string | null> = {};
  private thumbnailCache = new Map<number, string | null>();
  private productsSub: Subscription | null = null;
  private thumbnailsSub: Subscription | null = null;
  private searchSub: Subscription | null = null;

  private fb = inject(FormBuilder);
  private cdr = inject(ChangeDetectorRef);
  private productService = inject(ProductService);
  private vendorService = inject(VendorService);
  private categoryService = inject(CategoryService);

  products: Product[] = [];

  vendors: VendorOption[] = [];
  categories: CategoryOption[] = [];

  loading = false;
  filtersLoading = false;
  saving = false;

  editingId: number | null = null;

  // Server-side pagination
  currentPage = 0;
  pageSize = 10;
  totalPages = 0;
  totalElements = 0;

  // Server-side search and sorting
  search = '';
  sortBy = 'createdAt';
  direction = 'desc';

  // Server-side filters
  selectedVendorId: number | null = null;
  selectedCategoryId: number | null = null;
  selectedStatus = '';

  // Search debounce
  private searchSubject = new Subject<string>();

  errorMessage = '';
  successMessage = '';

  // Product image management
  imageManagerProductId: number | null = null;
  imageManagerProductName = '';

  productImages: ProductImage[] = [];

  selectedImageFile: File | null = null;
  imagePreviewUrl: string | null = null;

  imageLoading = false;
  imageUploading = false;
  deletingImageId: number | null = null;

  imageError = '';
  imageSuccess = '';

  private imageFileInput: HTMLInputElement | null = null;

  private readonly MAX_IMAGE_SIZE = 5 * 1024 * 1024;

  private readonly ALLOWED_IMAGE_TYPES = [
    'image/jpeg',
    'image/png',
    'image/webp'
  ];

  // Product form
  productForm = this.fb.nonNullable.group({
    vendorId: [0, [Validators.required, Validators.min(1)]],
    categoryId: [0, [Validators.required, Validators.min(1)]],
    name: ['', [Validators.required, Validators.maxLength(150)]],
    sku: ['', [Validators.required, Validators.maxLength(50)]],
    description: ['', Validators.maxLength(1000)],
    price: [0, [Validators.required, Validators.min(0.01)]]
  });

  ngOnInit(): void {

    this.loadInitialData();
    this.loadProducts();

    this.searchSub = this.searchSubject.pipe(
      debounceTime(300),
      distinctUntilChanged()
    ).subscribe(() => {

      this.currentPage = 0;
      this.loadProducts();

    });

  }

  ngOnDestroy(): void {
    this.clearImagePreview();
    this.productsSub?.unsubscribe();
    this.thumbnailsSub?.unsubscribe();
    this.searchSub?.unsubscribe();
    this.searchSubject.complete();
  }

  // Load vendors and categories (served from shared cache across navigation)
  loadInitialData(): void {

    this.filtersLoading = true;

    forkJoin({
      vendors: this.vendorService.getAll(),
      categories: this.categoryService.getAll()
    })
      .pipe(finalize(() => {
        this.filtersLoading = false;
        this.cdr.markForCheck();
      }))
      .subscribe({
        next: (data) => {

          this.vendors = data.vendors
            .filter((vendor: any) => vendor.status === 'ACTIVE')
            .map((vendor: any) => ({
              id: vendor.id,
              businessName: vendor.businessName
            }));

          this.categories = data.categories
            .filter((category: any) => category.active)
            .map((category: any) => ({
              id: category.id,
              name: category.name
            }));

          this.cdr.markForCheck();
        },
        error: (error) => {
          this.errorMessage =
            error.error?.detail || 'Unable to load product data.';
          this.cdr.markForCheck();
        }
      });

  }

  // Load products using backend pagination, sorting and filters (cancels stale in-flight requests)
  loadProducts(): void {

    this.productsSub?.unsubscribe();
    this.loading = true;
    this.errorMessage = '';
    this.cdr.markForCheck();

    this.productsSub = this.productService.getAll(
      this.currentPage,
      this.pageSize,
      this.sortBy,
      this.direction,
      this.search,
      this.selectedVendorId ?? undefined,
      this.selectedCategoryId ?? undefined,
      this.selectedStatus || undefined
    )
      .pipe(finalize(() => {
        this.loading = false;
        this.cdr.markForCheck();
      }))
      .subscribe({
      next: (response: ProductPage) => {

        this.products = response.content;

        // Read pagination information from nested page object
        this.totalPages = response.page.totalPages;
        this.totalElements = response.page.totalElements;
        this.currentPage = response.page.number;

        this.loadProductThumbnails(this.products);
        this.cdr.markForCheck();
      },
        error: (error) => {
          this.errorMessage =
            error.error?.detail || 'Unable to load products.';
          this.cdr.markForCheck();
        }
      });

  }

  // Search products
  onSearchChange(value: string): void {
    this.search = value;
    this.searchSubject.next(value);
  }

  // Apply filters
  onFilterChange(): void {
    this.currentPage = 0;
    this.loadProducts();
  }

  // Apply sorting
  onSortChange(): void {
    this.currentPage = 0;
    this.loadProducts();
  }

  // Navigate to a page
goToPage(page: number): void {

  if (!Number.isInteger(this.currentPage) || !Number.isInteger(page)) {
    return;
  }

  if (page < 0 || page >= this.totalPages) {
    return;
  }

  this.currentPage = page;
  this.loadProducts();
}

  // Change page size
  changePageSize(size: number): void {
    this.pageSize = size;
    this.currentPage = 0;
    this.loadProducts();
  }

  // Create or update product
  submit(): void {

    if (this.productForm.invalid) {
      this.productForm.markAllAsTouched();
      return;
    }

    const request: ProductRequest =
      this.productForm.getRawValue();

    this.saving = true;
    this.errorMessage = '';
    this.successMessage = '';

    const operation = this.editingId === null
      ? this.productService.create(request)
      : this.productService.update(this.editingId, request);

    operation
      .pipe(finalize(() => this.saving = false))
      .subscribe({
        next: () => {

          this.successMessage = this.editingId === null
            ? 'Product created successfully.'
            : 'Product updated successfully.';

          this.resetForm();
          this.loadProducts();

        },
        error: (error) => {
          this.errorMessage =
            error.error?.detail || 'Unable to save product.';
        }
      });

  }

  // Edit product
  edit(product: Product): void {

    this.editingId = product.id;

    this.productForm.patchValue({
      vendorId: product.vendorId,
      categoryId: product.categoryId,
      name: product.name,
      sku: product.sku,
      description: product.description ?? '',
      price: product.price
    });

    this.successMessage = '';
    this.errorMessage = '';

  }

  // Update product status
  changeStatus(
    product: Product,
    status: ProductStatus
  ): void {

    this.errorMessage = '';

    this.productService.updateStatus(product.id, { status })
      .subscribe({
        next: () => {
          this.successMessage = 'Product status updated.';
          this.loadProducts();
        },
        error: (error) => {
          this.errorMessage =
            error.error?.detail || 'Unable to update product status.';
        }
      });

  }

  // Delete product
  deleteProduct(product: Product): void {

    if (!confirm(`Delete product "${product.name}"?`)) {
      return;
    }

    this.errorMessage = '';

    this.productService.delete(product.id).subscribe({
      next: () => {

        if (this.editingId === product.id) {
          this.resetForm();
        }

        if (this.imageManagerProductId === product.id) {
          this.closeImageManager();
        }

        this.successMessage = 'Product deleted successfully.';
        this.loadProducts();

      },
      error: (error) => {
        this.errorMessage =
          error.error?.detail || 'Unable to delete product.';
      }
    });

  }

  // Open or close image manager
  openImageManager(product: Product): void {

    if (this.imageManagerProductId === product.id) {
      this.closeImageManager();
      return;
    }

    this.clearImagePreview();

    this.imageManagerProductId = product.id;
    this.imageManagerProductName = product.name;

    this.productImages = [];
    this.imageError = '';
    this.imageSuccess = '';

    this.loadProductImages(product.id);

  }

  // Retrieve product gallery
  loadProductImages(productId: number): void {

    this.imageLoading = true;
    this.imageError = '';

    this.productService.getProductImages(productId)
      .pipe(finalize(() => {
        this.imageLoading = false;
        this.cdr.markForCheck();
      }))
      .subscribe({
        next: (images) => {
          this.productImages = images;
          this.cdr.markForCheck();
        },
        error: (error) => {
          this.imageError =
            error.error?.detail || 'Unable to load product images.';
          this.cdr.markForCheck();
        }
      });

  }

  // Select and preview one image
  onImageSelected(event: Event): void {

    const input = event.target as HTMLInputElement;

    // Remember the native file input
    this.imageFileInput = input;

    const file = input.files?.[0];

    this.clearImagePreview();

    this.imageError = '';
    this.imageSuccess = '';

    if (!file) {
      return;
    }

    if (!this.ALLOWED_IMAGE_TYPES.includes(file.type)) {
      this.imageError = 'Only JPEG, PNG and WebP images are allowed.';
      return;
    }

    if (file.size > this.MAX_IMAGE_SIZE) {
      this.imageError = 'Image size must not exceed 5 MB.';
      return;
    }

    this.selectedImageFile = file;
    this.imagePreviewUrl = URL.createObjectURL(file);

  }

  // Upload selected image
  uploadSelectedImage(): void {

    if (
      this.imageManagerProductId === null ||
      this.selectedImageFile === null
    ) {
      this.imageError = 'Please select an image first.';
      return;
    }

    this.imageUploading = true;
    this.imageError = '';
    this.imageSuccess = '';

    const productId = this.imageManagerProductId;

    this.productService.uploadProductImage(
      productId,
      this.selectedImageFile
    )
      .pipe(finalize(() => {
        this.imageUploading = false;
        this.cdr.markForCheck();
      }))
      .subscribe({
        next: () => {

          this.imageSuccess = 'Image uploaded successfully.';

          this.clearImagePreview();
          this.thumbnailCache.delete(productId);
          this.loadProductImages(productId);
          this.loadProductThumbnails(this.products);
          this.cdr.markForCheck();
        },
        error: (error) => {
          this.imageError =
            error.error?.detail || 'Unable to upload image.';
          this.cdr.markForCheck();
        }
      });

  }

  // Delete one gallery image
  deleteProductImage(image: ProductImage): void {

    if (this.imageManagerProductId === null) {
      return;
    }

    if (!confirm('Are you sure you want to delete this image?')) {
      return;
    }

    const productId = this.imageManagerProductId;

    this.deletingImageId = image.id;
    this.imageError = '';
    this.imageSuccess = '';

    this.productService.deleteProductImage(
      productId,
      image.id
    )
      .pipe(finalize(() => {
        this.deletingImageId = null;
        this.cdr.markForCheck();
      }))
      .subscribe({
        next: () => {

          this.imageSuccess = 'Image deleted successfully.';
          this.thumbnailCache.delete(productId);
          this.loadProductImages(productId);
          this.loadProductThumbnails(this.products);
          this.cdr.markForCheck();
        },
        error: (error) => {
          this.imageError =
            error.error?.detail || 'Unable to delete image.';
          this.cdr.markForCheck();
        }
      });

  }

  // Clear selected image and preview URL
  clearImagePreview(): void {

    if (this.imagePreviewUrl) {
      URL.revokeObjectURL(this.imagePreviewUrl);
    }

    this.imagePreviewUrl = null;
    this.selectedImageFile = null;

    // Reset the input so the same file can be selected again
    if (this.imageFileInput) {
      this.imageFileInput.value = '';
    }

  }

  // Close image manager
  closeImageManager(): void {

    this.clearImagePreview();

    this.imageManagerProductId = null;
    this.imageManagerProductName = '';

    this.productImages = [];
    this.imageError = '';
    this.imageSuccess = '';

  }

  // Reset product form
  resetForm(): void {

    this.editingId = null;

    this.productForm.reset({
      vendorId: 0,
      categoryId: 0,
      name: '',
      sku: '',
      description: '',
      price: 0
    });

  }

  
  // Optimize gallery image URL via Cloudinary delivery transforms
  getGalleryImageUrl(url: string): string {
    return optimizeCloudinaryUrl(url, 420, 420);
  }

  // Load thumbnails for visible products using batch request + in-memory cache
  loadProductThumbnails(products: Product[]): void {

    this.thumbnailsSub?.unsubscribe();

    if (products.length === 0) {
      this.productImageUrls = {};
      return;
    }

    const imageMap: Record<number, string | null> = {};
    const missingIds: number[] = [];

    for (const product of products) {
      if (this.thumbnailCache.has(product.id)) {
        imageMap[product.id] = this.thumbnailCache.get(product.id) ?? null;
      } else {
        imageMap[product.id] = null;
        missingIds.push(product.id);
      }
    }

    // Apply cached thumbnails immediately to avoid flicker
    this.productImageUrls = imageMap;
    this.cdr.markForCheck();

    if (missingIds.length === 0) {
      return;
    }

    this.thumbnailsSub = this.productService.getProductThumbnails(missingIds)
      .subscribe({

        next: (thumbnails: ProductThumbnailResponse[]) => {

          const fetchedMap = new Map<number, string>();
          thumbnails.forEach(t => {
            fetchedMap.set(t.productId, optimizeCloudinaryUrl(t.imageUrl, 150, 150));
          });

          const updatedMap: Record<number, string | null> = { ...this.productImageUrls };
          for (const id of missingIds) {
            const optimized = fetchedMap.get(id) ?? null;
            this.thumbnailCache.set(id, optimized);
            updatedMap[id] = optimized;
          }

          this.productImageUrls = updatedMap;
          this.cdr.markForCheck();
        },

        error: (error) => {
          console.error('Unable to load product thumbnails', error);
          this.cdr.markForCheck();
        }

      });

  }


}
