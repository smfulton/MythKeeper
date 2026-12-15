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

export interface AuthResponse {
    token: string;
    user: UserResponse;
}

export async function login(request: LoginRequest): Promise<AuthResponse> {
    const response = await api.post<AuthResponse>("/v1/auth/login", request);
    return response.data;
}

export async function register(request: RegisterRequest): Promise<UserResponse> {
    const response = await api.post<UserResponse>("/v1/auth/register", request);
    return response.data;
}
