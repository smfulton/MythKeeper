/**
 * A search result the workspace is jumping to. `key` changes on every jump, so picking
 * the same result twice still re-reveals it after the user closed or filtered it away.
 */
export interface SearchFocus {
    id: string;
    key: string;
}
