import { api } from "../../../api/client";

/** Who runs this site, as its operator set it; null where they haven't. */
export interface LegalInfo {
    operator: string | null;
    contact: string | null;
    jurisdiction: string | null;
}

export async function getLegalInfo(): Promise<LegalInfo> {
    const response = await api.get<LegalInfo>("/v1/legal");
    return response.data;
}
