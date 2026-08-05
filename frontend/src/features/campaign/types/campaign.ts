export interface CampaignResponse {
    id: number;
    name: string;
    description: string;
    system: string;
    createdAt: string;
}


export interface CreateCampaignRequest {
    name: string;
    description: string;
    system: string;
}