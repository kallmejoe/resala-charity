package com.resala.donation;

public class TaxReceiptDecorator extends ReceiptDecorator {

    public TaxReceiptDecorator(Receipt wrapped) {
        super(wrapped);
    }

    @Override
    public String getText() {
        return super.getText() + "\n--- Tax section ---\n"
            + "This donation to a registered charity may be deducted from taxable income.\n"
            + "Keep this receipt with your yearly statement.";
    }
}
