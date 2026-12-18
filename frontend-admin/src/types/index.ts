export type RoleName = "USER" | "ADMIN" | "SUPER_ADMIN";

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface ErrorResponse {
  timestamp: string;
  status: number;
  error: string;
  code: string;
  message: string;
  path: string;
  fieldErrors: { field: string; message: string; rejectedValue: string | null }[];
  details: unknown[];
}

export interface FieldErrorDetail {
  field: string;
  message: string;
  rejectedValue: string | null;
}

export interface UserResponse {
  id: number;
  name: string;
  email: string;
  phone: string | null;
  role: RoleName;
  enabled: boolean;
  createdAt: string;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
  user: { id: number; name: string; email: string; role: RoleName };
}

export interface UserSummary {
  id: number;
  name: string;
  email: string;
  role: RoleName;
}

export interface RegisterRequest {
  name: string;
  email: string;
  password: string;
  phone?: string;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface CategoryResponse {
  id: number;
  name: string;
  description: string | null;
}

export interface ProductResponse {
  id: number;
  name: string;
  description: string | null;
  sku: string;
  price: number;
  categoryId: number;
  categoryName: string;
  enabled: boolean;
  inStock: boolean;
  availableQuantity: number;
}

export interface AdminProductResponse {
  id: number;
  name: string;
  description: string | null;
  sku: string;
  price: number;
  categoryId: number;
  categoryName: string;
  enabled: boolean;
  availableQuantity: number;
  createdAt: string;
  updatedAt: string;
}

export interface AddressRequest {
  fullName: string;
  line1: string;
  line2?: string;
  city: string;
  state: string;
  postalCode: string;
  country: string;
  phone: string;
  isDefault?: boolean;
}

export interface AddressResponse {
  id: number;
  fullName: string;
  line1: string;
  line2: string | null;
  city: string;
  state: string;
  postalCode: string;
  country: string;
  phone: string;
  isDefault: boolean;
}

export interface CartItemResponse {
  itemId: number;
  productId: number;
  name: string;
  unitPrice: number;
  quantity: number;
  lineTotal: number;
  availableQuantity: number;
  enabled: boolean;
}

export interface CartResponse {
  cartId: number;
  items: CartItemResponse[];
  subtotal: number;
  totalItems: number;
}

export interface CartIssue {
  type: "PRODUCT_DISABLED" | "PRODUCT_NOT_FOUND" | "INSUFFICIENT_STOCK" | "PRICE_CHANGED" | "CART_EMPTY";
  productId?: number;
  productName?: string;
  requested?: number;
  available?: number;
  oldPrice?: number;
  newPrice?: number;
  blocking: boolean;
}

export interface CartValidationResponse {
  valid: boolean;
  issues: CartIssue[];
  subtotal: number;
}

export interface CheckoutRequest {
  addressId: number;
  paymentMethod: "COD" | "MOCK_CARD";
  simulatePaymentFailure?: boolean;
}

export interface OrderItemResponse {
  productId: number;
  productName: string;
  sku: string;
  unitPrice: number;
  quantity: number;
  lineTotal: number;
}

export interface OrderResponse {
  id: number;
  orderNumber: string;
  userId: number;
  status: "PLACED" | "CANCELLED";
  paymentMethod: "COD" | "MOCK_CARD";
  paymentStatus: "PENDING" | "PAID" | "FAILED";
  totalAmount: number;
  shippingAddress: string;
  items: OrderItemResponse[];
  placedAt: string;
}

export interface UpdateInventoryRequest {
  mode: "SET" | "ADJUST";
  quantity: number;
}

export interface UpdateStatusRequest {
  enabled: boolean;
}

export interface AssignCategoryRequest {
  categoryId: number;
}

export interface UpdatePriceRequest {
  price: number;
}

export interface UpdateUserRoleRequest {
  role: RoleName;
}

export interface UpdateUserStatusRequest {
  enabled: boolean;
}

export interface CreateProductRequest {
  name: string;
  description?: string;
  sku: string;
  price: number;
  categoryId: number;
  initialStock: number;
  enabled?: boolean;
}
