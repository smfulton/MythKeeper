export interface PlayerCharacterResponse {

    id: number;

    name: string;

    race: string;

    className: string;

    level: number;

    description: string;

    ownerUsername: string;

    createdAt: string;

}

export interface CreatePlayerCharacterRequest {

    name: string;

    race: string;

    className: string;

    level: number;

    description: string;

}