import { api } from "./client";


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

}



export async function login(
    request: LoginRequest
): Promise<AuthResponse> {


    const response = await api.post(
        "/v1/auth/login",
        request
    );


    return response.data;

}



export async function register(
    request: RegisterRequest
): Promise<void> {


    await api.post(
        "/v1/auth/register",
        request
    );

}



export async function getCurrentUser() {


    const response = await api.get(
        "/v1/auth/me"
    );


    return response.data;

}