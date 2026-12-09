package com.huntercodexs.banksimulator.dto;

import com.huntercodexs.banksimulator.database.model.AccountEntity;
import com.huntercodexs.banksimulator.database.model.EntryEntity;
import com.huntercodexs.banksimulator.pix.ReceiverCharge;

public final class BankMapper {

    private BankMapper() {
    }

    public static AccountDto toDto(AccountEntity account) {
        return new AccountDto(account.getHolderName(), account.getBranch(), account.getNumber(), account.getBalance());
    }

    public static EntryDto toDto(EntryEntity entry) {
        return new EntryDto(entry.getPublicId(), entry.getKind().name(), entry.getAmount(), entry.getCounterparty(),
                entry.getDescription(), entry.getStatus().name(),
                entry.getReturnReason() == null ? null : entry.getReturnReason().name(), entry.getEndToEndId(),
                entry.getCreatedAt());
    }

    public static PixPreviewDto toPreview(ReceiverCharge charge) {
        return new PixPreviewDto(charge.getReceiverName(), charge.getAmount(), charge.getExpiresAt(),
                charge.getDescription());
    }

    public static PixPaymentDto toPayment(EntryEntity entry) {
        return new PixPaymentDto(entry.getEndToEndId(), entry.getStatus().name(), entry.getCounterparty(),
                entry.getAmount(), entry.getDescription(), entry.getCreatedAt(),
                entry.getReturnReason() == null ? null : entry.getReturnReason().name());
    }
}
