import { api } from "./client";

export interface UserResponse {
    id: number;
    username: string;
    displayName: string;
}


export async function getCurrentUser()
: Promise<UserResponse> {

    const response = await api.get<UserResponse>(
        "/v1/auth/me"
    );

    return response.data;
}