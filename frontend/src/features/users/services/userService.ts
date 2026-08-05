import { api } from "../../../api/client";

export interface UserResponse {
    id: number;
    username: string;
    displayName: string;
}


export async function getCurrentUser()
: Promise<UserResponse> {

    const response = await api.get<UserResponse>(
        "/v1/users/me"
    );

    return response.data;
}