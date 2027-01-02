package com.write.api.adapters.out.qrcode;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.write.api.application.dto.url.GenerateUrlQrCodeDTO;
import com.write.api.core.domain.enums.QrCodeFormatEnum;
import com.write.api.core.domain.exception.InternalServerErrorException;
import com.write.api.ports.out.qrcode.QrCodeGenerator;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@Component
public class ZxingQrCodeGenerator implements QrCodeGenerator {

    private static final Map<EncodeHintType, Object> HINTS = Map.of(
            EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M,
            EncodeHintType.CHARACTER_SET, StandardCharsets.UTF_8.name(),
            EncodeHintType.MARGIN, 4
    );

    @Override
    public byte[] generate(String content, GenerateUrlQrCodeDTO dto) {
        try {
            if (dto.format() == QrCodeFormatEnum.SVG) {
                // Size 0: one unit per module, the SVG is scaled by the viewBox
                return toSvg(encode(content, 0), dto);
            }

            return toImage(encode(content, dto.size()), dto);
        } catch (WriterException | IOException e) {
            throw new InternalServerErrorException("Error generating the QR Code: " + e.getMessage());
        }
    }

    private BitMatrix encode(String content, int size) throws WriterException {
        return new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, HINTS);
    }

    private byte[] toImage(BitMatrix matrix, GenerateUrlQrCodeDTO dto) throws IOException {
        int foreground = Color.decode(dto.foregroundColor()).getRGB();
        int background = Color.decode(dto.backgroundColor()).getRGB();

        // Without alpha, because JPG does not support it
        BufferedImage image = new BufferedImage(matrix.getWidth(), matrix.getHeight(), BufferedImage.TYPE_INT_RGB);

        for (int y = 0; y < matrix.getHeight(); y++) {
            for (int x = 0; x < matrix.getWidth(); x++) {
                image.setRGB(x, y, matrix.get(x, y) ? foreground : background);
            }
        }

        ByteArrayOutputStream output = new ByteArrayOutputStream();

        if (!ImageIO.write(image, dto.format().name().toLowerCase(), output)) {
            throw new IOException("Format not supported: " + dto.format());
        }

        return output.toByteArray();
    }

    private byte[] toSvg(BitMatrix matrix, GenerateUrlQrCodeDTO dto) {
        StringBuilder path = new StringBuilder();

        for (int y = 0; y < matrix.getHeight(); y++) {
            for (int x = 0; x < matrix.getWidth(); x++) {
                if (matrix.get(x, y)) path.append("M").append(x).append(" ").append(y).append("h1v1h-1z");
            }
        }

        return """
                <svg xmlns="http://www.w3.org/2000/svg" width="%1$d" height="%1$d" viewBox="0 0 %2$d %3$d" shape-rendering="crispEdges">\
                <rect width="100%%" height="100%%" fill="%4$s"/><path fill="%5$s" d="%6$s"/></svg>
                """.formatted(
                dto.size(),
                matrix.getWidth(),
                matrix.getHeight(),
                dto.backgroundColor(),
                dto.foregroundColor(),
                path
        ).getBytes(StandardCharsets.UTF_8);
    }
}
