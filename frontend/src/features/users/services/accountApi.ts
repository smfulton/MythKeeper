import { api } from "../../../api/client";

export interface OwnedCampaign {
    id: string;
    name: string;
    otherMembers: number;
}

/** What deleting my account does to the campaigns I own. */
export interface DeletionPreview {
    /** Others play in these: they need another owner, or to be deleted, first. */
    mustHandOver: OwnedCampaign[];
    /** Nobody else is in these: they go with the account. */
    willDelete: OwnedCampaign[];
}

/** Everything about me, as a ZIP. */
export async function downloadMyData(): Promise<Blob> {
    return (await api.get<Blob>("/v1/users/me/export", { responseType: "blob" })).data;
}

export async function getDeletionPreview(): Promise<DeletionPreview> {
    return (await api.get<DeletionPreview>("/v1/users/me/deletion")).data;
}

/** For good. A wrong password is a 400; 409 if campaignIds are no longer the ones that would go too. */
export async function deleteAccount(password: string, campaignIds: string[]): Promise<void> {
    await api.post("/v1/users/me/delete", { password, campaignIds }, { withCredentials: true });
}
