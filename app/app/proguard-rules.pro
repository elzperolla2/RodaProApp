# RodaNorte — regras R8/ofuscação (release).
#
# Objetivo: ofuscar o app contra engenharia reversa sem quebrar nada em
# runtime. Compose, Retrofit, OkHttp, Room, Firebase e kotlinx.serialization
# trazem regras próprias (consumer rules) e não precisam de nada aqui.

# ---------------------------------------------------------------
# 1) Moshi por REFLEXÃO (KotlinJsonAdapterFactory).
# Os DTOs de rede usam @JsonClass(generateAdapter = true) — codegen,
# seguros sob R8. Mas o snapshot da conta e a config do robô são
# serializados com KotlinJsonAdapterFactory (kotlin-reflect): essas classes
# precisam ficar intactas, senão backup/restauração quebram em runtime.
# ---------------------------------------------------------------
-keep class com.example.data.repository.AccountSnapshot { *; }
-keep class com.example.data.repository.AccountSnapshot$* { *; }
-keep class com.example.data.local.JourneyEntity { *; }
-keep class com.example.data.local.RideEntity { *; }
-keep class com.example.data.local.FuelingEntity { *; }
-keep class com.example.data.local.ExpenseEntity { *; }
-keep class com.example.data.local.VehicleProfileEntity { *; }
-keep class com.example.data.local.NeighborhoodRuleEntity { *; }
-keep class com.example.data.local.MaintenanceItemEntity { *; }
-keep class com.example.data.local.MaintenanceLogEntity { *; }
-keep class com.example.domain.rides.RideEvaluationConfig { *; }
-keep class com.example.domain.rides.RideEvaluationConfig$* { *; }
-keep class com.example.domain.rides.RobotPlatformFilter { *; }

# Enumerações lidas por valueOf em DataStore/parser: mantém os nomes.
-keepclassmembers enum com.example.domain.rides.** { *; }
-keepclassmembers enum com.example.data.local.** { *; }

# ---------------------------------------------------------------
# 2) Diagnóstico de crash sem entregar o código.
# Nomes de arquivo ofuscados + mapping em build/outputs/mapping/ para
# retrace quando necessário.
# ---------------------------------------------------------------
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Não ofuscar o nome do modelo de impressão (facilita suporte via adb).
-keepnames class com.example.data.local.PrintJob
-keepnames class com.example.data.local.PrintUploadQueue

# Ofuscação agressiva do resto (default R8 já renomeia classes/métodos).
# Nada mais a declarar: bibliotecas cuidam de si.
