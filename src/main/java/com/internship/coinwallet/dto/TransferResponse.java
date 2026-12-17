package com.internship.coinwallet.dto;

public class TransferResponse {

    private TransactionResponse debit;
    private TransactionResponse credit;

    public TransferResponse() {
    }

    public TransferResponse(
            TransactionResponse debit,
            TransactionResponse credit) {
        this.debit = debit;
        this.credit = credit;
    }

    public TransactionResponse getDebit() {
        return debit;
    }

    public void setDebit(TransactionResponse debit) {
        this.debit = debit;
    }

    public TransactionResponse getCredit() {
        return credit;
    }

    public void setCredit(TransactionResponse credit) {
        this.credit = credit;
    }
}