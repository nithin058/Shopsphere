export type UserRole = 'CUSTOMER' | 'VENDOR' | 'ADMIN';

export interface AuthUser {
  id: number;
  fullName: string;
  email: string;
  role: UserRole;
  active: boolean;
  vendorId: number | null;
  vendorStatus: string | null;
  createdAt: string;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface CustomerRegisterRequest {
  fullName: string;
  email: string;
  password: string;
}

export interface VendorRegisterRequest {
  fullName: string;
  email: string;
  password: string;
  businessName: string;
  phone: string;
  description?: string;
}

export interface LoginResponse {
  message: string;
  user: AuthUser;
  tokenType: string;
  accessToken: string;
  expiresIn: number;
  refreshToken: string;
  refreshExpiresIn: number;
}

export interface VerifyOtpResponse {
  resetToken: string;
  expiresIn: number;
}

export interface MessageResponse {
  message: string;
}

export interface OAuth2ProvidersResponse {
  google: boolean;
  googleAuthorizationUrl: string;
}
