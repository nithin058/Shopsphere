export function statusBadgeClass(status: string | null | undefined): string {
  switch ((status ?? '').toUpperCase()) {
    case 'ACTIVE':
    case 'DELIVERED':
    case 'SUCCESS':
    case 'ACCEPTED':
    case 'CONFIRMED':
      return 'ss-badge ss-badge-success';
    case 'PENDING':
    case 'PROCESSING':
    case 'DRAFT':
      return 'ss-badge ss-badge-warning';
    case 'SHIPPED':
      return 'ss-badge ss-badge-info';
    case 'CANCELLED':
    case 'SUSPENDED':
    case 'FAILED':
    case 'INACTIVE':
      return 'ss-badge ss-badge-danger';
    case 'REFUNDED':
      return 'ss-badge ss-badge-purple';
    default:
      return 'ss-badge ss-badge-neutral';
  }
}

export function formatInr(amount: number | null | undefined): string {
  const value = Number(amount ?? 0);
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 2
  }).format(value);
}
