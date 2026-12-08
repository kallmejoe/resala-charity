package com.resala.donation;

/**
 * DECORATOR (like Head First's CondimentDecorator): is-a Receipt and has-a Receipt.
 * By default it just passes the wrapped text through; subclasses add their part.
 */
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
