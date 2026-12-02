package com.tnbank.mobile.core.security;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class CccdImageValidatorTest {
    @Test public void acceptsValidFrontTextWithOnePortrait() {
        String text = CccdImageValidator.normalize("CĂN CƯỚC IDENTITY CARD " +
                "Số định danh cá nhân 089206001433 Họ, chữ đệm và tên khai sinh " +
                "Ngày, tháng, năm sinh");
        assertEquals(CccdImageValidator.Result.VALID,
                CccdImageValidator.classifyFront(text, 1));
    }

    @Test public void rejectsFrontWithoutPortrait() {
        String text = CccdImageValidator.normalize("CĂN CƯỚC IDENTITY CARD " +
                "Số định danh cá nhân 089206001433 Họ, chữ đệm và tên khai sinh");
        assertEquals(CccdImageValidator.Result.NOT_CCCD,
                CccdImageValidator.classifyFront(text, 0));
    }

    @Test public void acceptsValidBackText() {
        String text = CccdImageValidator.normalize("Nơi cư trú Place of residence " +
                "Ngày, tháng, năm cấp Date of issue BỘ CÔNG AN IDVNM<<<<");
        assertEquals(CccdImageValidator.Result.VALID,
                CccdImageValidator.classifyBack(text));
    }

    @Test public void detectsSwappedSidesAndOrdinaryImage() {
        String front = CccdImageValidator.normalize("CĂN CƯỚC IDENTITY CARD " +
                "Số định danh cá nhân 089206001433 Họ, chữ đệm và tên khai sinh");
        assertEquals(CccdImageValidator.Result.WRONG_SIDE,
                CccdImageValidator.classifyBack(front));
        assertEquals(CccdImageValidator.Result.NOT_CCCD,
                CccdImageValidator.classifyBack("A HOLIDAY PHOTO AT THE BEACH"));
    }
}
