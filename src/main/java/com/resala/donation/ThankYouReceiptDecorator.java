package com.resala.donation;

public class ThankYouReceiptDecorator extends ReceiptDecorator {

    public ThankYouReceiptDecorator(Receipt wrapped) {
        super(wrapped);
    }

    @Override
    public String getText() {
        return super.getText() + "\n--- Thank you ---\n"
            + "Thank you for standing with Resala. Your gift reaches families who need it.";
    }
}
