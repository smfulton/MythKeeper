import type { PDFDict as PdfDict } from "pdf-lib";

/** One filled-in box of a PDF form. */
export interface PdfField {
    page: number;
    name: string;
    value: string;
}

/**
 * The form boxes of a PDF, in the order its pages list them, read in the browser: the file isn't uploaded. The
 * boxes are read from each page rather than from the document's form index, which D&D Beyond's sheets lack.
 */
export async function readPdfFields(file: ArrayBuffer): Promise<PdfField[]> {
    const { PDFArray, PDFDict, PDFDocument, PDFHexString, PDFName, PDFString } = await import("pdf-lib");
    const document = await PDFDocument.load(file, { ignoreEncryption: true, updateMetadata: false });

    const text = (value: unknown): string | null => {
        if (value instanceof PDFHexString) {
            return decodePdfText(hexBytes(value.asString()));
        }
        if (value instanceof PDFString) {
            return decodePdfText(value.asBytes());
        }
        if (value instanceof PDFName) {
            return value.decodeText();
        }
        return null;
    };
    // A box's name and value may sit on the field it belongs to rather than on the box itself.
    const inherited = (box: PdfDict, key: string): unknown => {
        for (let node: PdfDict | undefined = box, depth = 0; node && depth < 10; depth++) {
            const value = node.lookup(PDFName.of(key));
            if (value !== undefined) {
                return value;
            }
            node = node.lookupMaybe(PDFName.of("Parent"), PDFDict);
        }
        return undefined;
    };

    const fields: PdfField[] = [];
    document.getPages().forEach((page, index) => {
        const boxes = page.node.lookupMaybe(PDFName.of("Annots"), PDFArray);
        for (let i = 0; boxes && i < boxes.size(); i++) {
            const box = boxes.lookupMaybe(i, PDFDict);
            if (!box || box.lookup(PDFName.of("Subtype")) !== PDFName.of("Widget")) {
                continue;
            }
            const name = text(inherited(box, "T"));
            const value = text(inherited(box, "V"));
            if (name) {
                fields.push({ page: index + 1, name, value: value ?? "" });
            }
        }
    });
    return fields;
}

/**
 * The text of a PDF string. Tools that fill sheets (D&D Beyond among them) write Windows-1252 rather than the
 * PDF's own encoding, which differs only in the characters they use for bullets, quotes and dashes. (Not with a
 * TextDecoder: some runtimes decode Windows-1252 as Latin-1.)
 */
export function decodePdfText(bytes: Uint8Array): string {
    if (bytes.length >= 2 && bytes[0] === 0xfe && bytes[1] === 0xff) {
        return new TextDecoder("utf-16be").decode(bytes.subarray(2));
    }
    if (bytes.length >= 3 && bytes[0] === 0xef && bytes[1] === 0xbb && bytes[2] === 0xbf) {
        return new TextDecoder("utf-8").decode(bytes.subarray(3));
    }
    return Array.from(bytes, byte => (byte >= 0x80 && byte < 0xa0 ? WINDOWS_1252[byte - 0x80] : String.fromCharCode(byte))).join("");
}

/** The characters Windows-1252 has at 0x80–0x9F, where Latin-1 has control codes. */
const WINDOWS_1252 = "€\u0081‚ƒ„…†‡ˆ‰Š‹Œ\u008dŽ\u008f\u0090‘’“”•–—˜™š›œ\u009džŸ";

/** The bytes of a hex string's digits, which may be broken over lines ("FEFF0054…\n0061…"); an odd last digit is followed by 0. */
export function hexBytes(digits: string): Uint8Array {
    const clean = digits.replace(/[^0-9a-f]/gi, "");
    const padded = clean.length % 2 ? clean + "0" : clean;
    const bytes = new Uint8Array(padded.length / 2);
    for (let i = 0; i < bytes.length; i++) {
        bytes[i] = parseInt(padded.slice(i * 2, i * 2 + 2), 16);
    }
    return bytes;
}
