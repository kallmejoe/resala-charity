package com.resala.donation;

// decorator pattern: wraps a receipt and adds to it
public abstract class ReceiptDecorator extends Receipt {

    protected Receipt wrapped;

    protected ReceiptDecorator(Receipt wrapped) {
        this.wrapped = wrapped;
    }

    @Override
    public String getText() {
        return wrapped.getText();
    }
}
