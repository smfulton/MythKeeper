package com.seanfulton.MythKeeper.account;

import java.util.List;

/**
 * What deleting the account does to the campaigns the user owns.
 *
 * @param mustHandOver others play in these: they need another owner, or to be deleted, first
 * @param willDelete   nobody else is in these: they go with the account
 */
public record DeletionPreview(List<Owned> mustHandOver, List<Owned> willDelete) {

    public record Owned(String id, String name, int otherMembers) {}
}
