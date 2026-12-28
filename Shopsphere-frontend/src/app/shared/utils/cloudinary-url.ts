/**
 * Appends Cloudinary delivery transformations for appropriately sized,
 * compressed, modern-format (WebP/AVIF via f_auto) images without modifying
 * the canonical URL stored in MySQL.
 */
export function optimizeCloudinaryUrl(
  url: string | null | undefined,
  width: number,
  height: number = width
): string {
  if (!url) {
    return '';
  }

  const marker = '/image/upload/';
  const idx = url.indexOf(marker);
  if (idx === -1 || !url.includes('res.cloudinary.com')) {
    return url;
  }

  const afterMarker = url.substring(idx + marker.length);
  // Avoid double-transforming if transformations are already present
  if (afterMarker.startsWith('f_auto') || afterMarker.startsWith('w_')) {
    return url;
  }

  const transform = `f_auto,q_auto,w_${width},h_${height},c_pad,b_white/`;
  return `${url.substring(0, idx + marker.length)}${transform}${afterMarker}`;
}
