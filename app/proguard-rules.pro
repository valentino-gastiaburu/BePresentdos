# Enfoca — reglas R8.
# Hilt, Room y Compose traen sus propias reglas de consumidor; aquí solo lo propio.

-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile

# Servicio de accesibilidad, receptores y servicio en primer plano: se referencian desde el manifest.
-keep class com.chiddinos.enfoca.service.EnfocaAccessibilityService { *; }
-keep class com.chiddinos.enfoca.blocking.** { *; }

# Entidades y DAOs de Room (los usa código generado).
-keep class com.chiddinos.enfoca.data.db.** { *; }

# Enums que se guardan por nombre en DataStore.
-keepclassmembers enum com.chiddinos.enfoca.** { *; }
