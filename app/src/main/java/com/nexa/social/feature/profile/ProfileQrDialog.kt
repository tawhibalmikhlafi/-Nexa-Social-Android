package com.nexa.social.feature.profile

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.nexa.social.core.navigation.DeepLinkRouter

@Composable internal fun ProfileQrDialog(id:String,onDismiss:()->Unit,onShare:()->Unit){
    val link=DeepLinkRouter.userLink(id)
    val bitmap=remember(link){
        runCatching {
            val matrix=QRCodeWriter().encode(link,BarcodeFormat.QR_CODE,512,512)
            android.graphics.Bitmap.createBitmap(IntArray(512*512){i->if(matrix[i%512,i/512])android.graphics.Color.BLACK else android.graphics.Color.WHITE},512,512,android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
        }.getOrNull()
    }
    val clipboard=LocalClipboardManager.current
    AlertDialog(onDismissRequest=onDismiss,title={Text("رمز الملف الشخصي")},text={
        Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)){
            bitmap?.let{Image(it,"رمز QR لملف نيكسا",Modifier.size(240.dp).background(Color.White))}?:Text("تعذر إنشاء الرمز")
            Text("امسح الرمز لفتح الملف في نيكسا. تطبق صلاحيات الحساب كالمعتاد.")
            TextButton(onClick={clipboard.setText(AnnotatedString(link))}){Text("نسخ الرابط")}
        }
    },confirmButton={TextButton(onClick=onShare){Text("مشاركة الرابط")}},dismissButton={TextButton(onClick=onDismiss){Text("إغلاق")}})
}
