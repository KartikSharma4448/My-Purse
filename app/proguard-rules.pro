-keep class net.zetetic.database.sqlcipher.** { *; }
-keep class com.google.crypto.tink.** { *; }
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepclassmembers class * extends androidx.room.RoomDatabase {
    public abstract *** dao();
}
-keep class com.mypurse.vault.data.VaultCard { *; }
-keep class com.mypurse.vault.data.VaultDocument { *; }
-keep class androidx.biometric.** { *; }
-keep class androidx.media3.** { *; }
-dontwarn com.google.crypto.tink.**
-dontwarn net.zetetic.database.sqlcipher.**
