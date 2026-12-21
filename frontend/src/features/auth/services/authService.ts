import { api } from "../../../api/client";
import type { UserResponse } from "../../users/services/userService";

export interface LoginRequest {
    username: string;
    password: string;
}

export interface RegisterRequest {
    username: string;
    email: string;
    password: string;
    displayName: string;
}

/** The access token (short-lived; the refresh token arrives as an httpOnly cookie). */
export interface AuthResponse {
    token: string;
    user: UserResponse;
    /** Seconds until the token expires. */
    expiresIn: number;
}

export async function login(request: LoginRequest): Promise<AuthResponse> {
    const response = await api.post<AuthResponse>("/v1/auth/login", request);
    return response.data;
}

export async function register(request: RegisterRequest): Promise<UserResponse> {
    const response = await api.post<UserResponse>("/v1/auth/register", request);
    return response.data;
}

/** Revokes this device's refresh token and clears its cookie. */
export async function logout(): Promise<void> {
    await api.post("/v1/auth/logout");
}

/** Emails a link to set a new password, if the address has an account. The answer is the same either way. */
export async function requestPasswordReset(email: string): Promise<void> {
    await api.post("/v1/auth/password-reset", { email: email.trim() });
}

/** Sets a new password with the token from the emailed link; every device is signed out. */
export async function resetPassword(token: string, newPassword: string): Promise<void> {
    await api.post("/v1/auth/password-reset/confirm", { token, newPassword });
}
