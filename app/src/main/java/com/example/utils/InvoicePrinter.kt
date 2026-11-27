package com.example.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.data.model.Invoice
import com.example.data.model.InvoiceItem
import com.example.data.model.Quotation
import com.example.data.model.QuotationItem
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class PrintFormat(val label: String) {
    A4_PDF("A4 PDF / Print"),
    THERMAL_80MM("80mm Thermal"),
    THERMAL_58MM("58mm Thermal")
}

object InvoicePrinter {

    private var activeWebView: WebView? = null

    fun printQuotation(
        context: Context,
        quotation: Quotation,
        items: List<QuotationItem>,
        format: PrintFormat
    ) {
        val html = buildQuotationHtml(quotation, items, format)
        launchPrintJob(context, "SmartTrade_${quotation.quotationNumber}", html, format)
    }

    fun printInvoice(
        context: Context,
        invoice: Invoice,
        items: List<InvoiceItem>,
        format: PrintFormat
    ) {
        val html = buildInvoiceHtml(invoice, items, format)
        launchPrintJob(context, "SmartTrade_${invoice.invoiceNumber}", html, format)
    }

    private fun launchPrintJob(
        context: Context,
        jobName: String,
        html: String,
        format: PrintFormat
    ) {
        val webView = WebView(context)
        activeWebView = webView
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
                val adapter = view.createPrintDocumentAdapter(jobName)
                val attrs = when (format) {
                    PrintFormat.A4_PDF -> PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                        .build()
                    PrintFormat.THERMAL_80MM -> PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize("THERMAL_80", "80mm Thermal", 3150, 11000))
                        .build()
                    PrintFormat.THERMAL_58MM -> PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize("THERMAL_58", "58mm Thermal", 2280, 11000))
                        .build()
                }
                printManager.print(jobName, adapter, attrs)
                activeWebView = null
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/HTML", "UTF-8", null)
    }

    fun shareText(context: Context, title: String, body: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun shareOnWhatsApp(context: Context, phone: String?, message: String) {
        val cleanPhone = phone.orEmpty().filter { it.isDigit() }.let {
            when {
                it.length == 10 -> "91$it"
                else -> it
            }
        }
        val encoded = URLEncoder.encode(message, "UTF-8")
        val url = if (cleanPhone.isNotBlank()) {
            "https://wa.me/$cleanPhone?text=$encoded"
        } else {
            "https://wa.me/?text=$encoded"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            shareText(context, "Share via WhatsApp", message)
        }
    }

    fun formatDate(millis: Long): String =
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(millis))

    private fun escapeHtml(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

    private fun buildQuotationHtml(
        q: Quotation,
        items: List<QuotationItem>,
        format: PrintFormat
    ): String {
        val isThermal = format != PrintFormat.A4_PDF
        val widthCss = when (format) {
            PrintFormat.A4_PDF -> "100%"
            PrintFormat.THERMAL_80MM -> "76mm"
            PrintFormat.THERMAL_58MM -> "54mm"
        }
        val dateStr = formatDate(q.createdAt?.toDate()?.time ?: System.currentTimeMillis())
        val validStr = formatDate(q.validUntilMillis)
        val rows = items.joinToString("") { item ->
            if (isThermal) {
                """<tr><td colspan="3"><b>${escapeHtml(item.productName)}</b></td></tr>
                   <tr><td>${item.quantity} ${escapeHtml(item.unit)} x ₹${"%.2f".format(item.rate)}</td><td>GST ${item.gstPercent}%</td><td style="text-align:right">₹${"%.2f".format(item.lineTotal)}</td></tr>"""
            } else {
                """<tr>
                   <td>${escapeHtml(item.productName)}</td>
                   <td>${escapeHtml(item.hsnCode)}</td>
                   <td>${item.quantity} ${escapeHtml(item.unit)}</td>
                   <td>₹${"%.2f".format(item.rate)}</td>
                   <td>${item.discountPercent}%</td>
                   <td>${item.gstPercent}%</td>
                   <td style="text-align:right">₹${"%.2f".format(item.lineTotal)}</td>
                   </tr>"""
            }
        }
        return """
            <html><head><style>
            body { font-family: sans-serif; color: #0F172A; width: $widthCss; margin: 0 auto; font-size: ${if (isThermal) "11px" else "12px"}; }
            .hdr { background: #0D1B3E; color: #fff; padding: 12px; border-radius: 6px; }
            .mono { font-family: monospace; }
            table { width: 100%; border-collapse: collapse; margin-top: 10px; }
            th, td { border-bottom: 1px solid #CBD5E1; padding: 6px 4px; text-align: left; }
            th { background: #EFF3F8; font-weight: 600; }
            .tot { margin-top: 12px; text-align: right; }
            </style></head><body>
            <div class="hdr">
              <div style="font-size:16px;font-weight:700">${escapeHtml(q.businessName)}</div>
              <div>GSTIN: <span class="mono">${escapeHtml(q.businessGstin)}</span></div>
              <div>${escapeHtml(q.businessAddress)}</div>
            </div>
            <h3>QUOTATION #${escapeHtml(q.quotationNumber)}</h3>
            <p><b>To:</b> ${escapeHtml(q.customerName)} (${escapeHtml(q.customerCategory)})<br/>
            GSTIN: ${escapeHtml(q.customerGstin.ifBlank { "Unregistered" })}<br/>
            Address: ${escapeHtml(q.customerAddress)}<br/>
            Date: $dateStr | Valid Until: $validStr</p>
            <table>
              ${if (isThermal) "<tr><th>Item</th><th>Tax</th><th style='text-align:right'>Amt</th></tr>" else "<tr><th>Product</th><th>HSN</th><th>Qty</th><th>Rate</th><th>Disc</th><th>GST</th><th style='text-align:right'>Total</th></tr>"}
              $rows
            </table>
            <div class="tot">
              <div>Subtotal: ₹${"%.2f".format(q.subtotal)}</div>
              <div>Discount: -₹${"%.2f".format(q.discountTotal)}</div>
              <div>GST: ₹${"%.2f".format(q.gstTotal)}</div>
              <div style="font-size:15px;font-weight:700;margin-top:4px">Grand Total: ₹${"%.2f".format(q.grandTotal)}</div>
            </div>
            <p style="margin-top:14px;font-size:10px;color:#475569"><b>Terms:</b><br/>${escapeHtml(q.terms).replace("\n", "<br/>")}</p>
            </body></html>
        """.trimIndent()
    }

    private fun buildInvoiceHtml(
        inv: Invoice,
        items: List<InvoiceItem>,
        format: PrintFormat
    ): String {
        val isThermal = format != PrintFormat.A4_PDF
        val widthCss = when (format) {
            PrintFormat.A4_PDF -> "100%"
            PrintFormat.THERMAL_80MM -> "76mm"
            PrintFormat.THERMAL_58MM -> "54mm"
        }
        val dateStr = formatDate(inv.createdAt?.toDate()?.time ?: System.currentTimeMillis())
        val rows = items.joinToString("") { item ->
            if (isThermal) {
                """<tr><td colspan="3"><b>${escapeHtml(item.productName)}</b> (${escapeHtml(item.hsnCode)})</td></tr>
                   <tr><td>${item.quantity} ${escapeHtml(item.unit)} x ₹${"%.2f".format(item.rate)}</td><td>GST ${item.gstPercent}%</td><td style="text-align:right">₹${"%.2f".format(item.lineTotal)}</td></tr>"""
            } else {
                """<tr>
                   <td>${escapeHtml(item.productName)}</td>
                   <td>${escapeHtml(item.hsnCode)}</td>
                   <td>${item.quantity} ${escapeHtml(item.unit)}</td>
                   <td>₹${"%.2f".format(item.rate)}</td>
                   <td>₹${"%.2f".format(item.taxableAmount)}</td>
                   <td>${item.gstPercent}% (₹${"%.2f".format(item.gstAmount)})</td>
                   <td style="text-align:right">₹${"%.2f".format(item.lineTotal)}</td>
                   </tr>"""
            }
        }
        val taxBreakdown = if (inv.interState) {
            "<div>IGST: ₹${"%.2f".format(inv.igstAmount)}</div>"
        } else {
            "<div>CGST: ₹${"%.2f".format(inv.cgstAmount)} | SGST: ₹${"%.2f".format(inv.sgstAmount)}</div>"
        }
        return """
            <html><head><style>
            body { font-family: sans-serif; color: #0F172A; width: $widthCss; margin: 0 auto; font-size: ${if (isThermal) "11px" else "12px"}; }
            .hdr { background: #0D1B3E; color: #fff; padding: 12px; border-radius: 6px; }
            .mono { font-family: monospace; }
            table { width: 100%; border-collapse: collapse; margin-top: 10px; }
            th, td { border-bottom: 1px solid #CBD5E1; padding: 6px 4px; text-align: left; }
            th { background: #EFF3F8; font-weight: 600; }
            .tot { margin-top: 12px; text-align: right; }
            </style></head><body>
            <div class="hdr">
              <div style="font-size:16px;font-weight:700">${escapeHtml(inv.businessName)}</div>
              <div>GSTIN: <span class="mono">${escapeHtml(inv.businessGstin)}</span> | State: ${escapeHtml(inv.businessStateCode)}</div>
              <div>${escapeHtml(inv.businessAddress)}</div>
            </div>
            <h3>${escapeHtml(inv.invoiceType.replace("_", " "))} #${escapeHtml(inv.invoiceNumber)}</h3>
            <p><b>Billed To:</b> ${escapeHtml(inv.customerName)}<br/>
            GSTIN: ${escapeHtml(inv.customerGstin.ifBlank { "Unregistered" })} | State: ${escapeHtml(inv.customerStateCode)}<br/>
            Address: ${escapeHtml(inv.customerAddress)}<br/>
            Date: $dateStr | Payment: <b>${escapeHtml(inv.paymentStatus)}</b></p>
            <table>
              ${if (isThermal) "<tr><th>Item</th><th>Tax</th><th style='text-align:right'>Total</th></tr>" else "<tr><th>Product</th><th>HSN</th><th>Qty</th><th>Rate</th><th>Taxable</th><th>GST</th><th style='text-align:right'>Total</th></tr>"}
              $rows
            </table>
            <div class="tot">
              <div>Taxable Amount: ₹${"%.2f".format(inv.taxableAmount)}</div>
              $taxBreakdown
              <div style="font-size:15px;font-weight:700;margin-top:4px">Grand Total: ₹${"%.2f".format(inv.grandTotal)}</div>
              <div>Paid: ₹${"%.2f".format(inv.paidAmount)} | Balance: ₹${"%.2f".format((inv.grandTotal - inv.paidAmount).coerceAtLeast(0.0))}</div>
            </div>
            <div style="margin-top:24px;text-align:right;font-size:11px">For ${escapeHtml(inv.businessName)}<br/><br/><b>Authorized Signatory</b></div>
            </body></html>
        """.trimIndent()
    }
}
