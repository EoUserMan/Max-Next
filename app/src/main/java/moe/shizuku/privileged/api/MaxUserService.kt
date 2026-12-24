package moe.shizuku.privileged.api

import android.os.Build
import android.os.Binder
import android.os.Parcel
import android.os.Process
import java.io.File
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import java.util.concurrent.TimeUnit

/** Independent MAX Binder API. Only the app UID that started it, ADB shell and ROOT may call it. */
class MaxUserService(private val authorizedAppUid: Int) : IMaxUserService.Stub() {
    private val permissionLock = ReentrantLock()
    private val grantsFile = File("/data/local/tmp/max-access-grants.txt")
    private val requestsFile = File("/data/local/tmp/max-access-requests.txt")

    private fun grantedUids(): Set<Int> = runCatching {
        grantsFile.readLines().mapNotNull { it.substringBefore('\t').toIntOrNull() }.toSet()
    }.getOrDefault(emptySet())

    private fun records(file: File): List<String> = runCatching { file.readLines().filter { it.isNotBlank() } }.getOrDefault(emptyList())

    private fun saveRecords(file: File, lines: List<String>) {
        val temp = File(file.parentFile, file.name + ".tmp")
        temp.writeText(lines.distinct().joinToString("\n") + if (lines.isEmpty()) "" else "\n")
        if (!temp.renameTo(file)) {
            file.writeText(lines.distinct().joinToString("\n") + if (lines.isEmpty()) "" else "\n")
            temp.delete()
        }
    }

    private fun isManagerUid(uid: Int): Boolean =
        uid == authorizedAppUid || uid == 0 || uid == 2000

    private fun packageBelongsToUid(packageName: String, uid: Int): Boolean {
        if (!packageName.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+"))) return false
        return try {
            val p = ProcessBuilder("cmd", "package", "list", "packages", "--uid", uid.toString())
                .redirectErrorStream(true).start()
            val output = p.inputStream.bufferedReader().use { it.readText().take(12000) }
            p.waitFor(5, TimeUnit.SECONDS) && output.lineSequence().any {
                it.trim() == "package:$packageName"
            }
        } catch (_: Exception) { false }
    }

    override fun requestAccess(packageName: String, requestedUid: Int): Boolean {
        val caller = Binder.getCallingUid()
        if (caller != requestedUid || requestedUid <= 1000 || !packageBelongsToUid(packageName, requestedUid)) return false
        return permissionLock.withLock {
            val row = "$requestedUid\\t$packageName"
            val rows = records(requestsFile).toMutableList()
            if (row !in rows) rows.add(row)
            runCatching { saveRecords(requestsFile, rows) }.isSuccess
        }
    }

    override fun isAccessGranted(requestedUid: Int): Boolean {
        val caller = Binder.getCallingUid()
        return caller == requestedUid && (caller == authorizedAppUid || caller == 0 || caller == 2000 || caller in grantedUids())
    }

    override fun grantAccess(requestedUid: Int): Boolean {
        if (!isManagerUid(Binder.getCallingUid()) || requestedUid <= 1000) return false
        return permissionLock.withLock {
            val request = records(requestsFile).firstOrNull { it.substringBefore('\t').toIntOrNull() == requestedUid }
                ?: return@withLock false
            val rows = records(grantsFile).filterNot { it.substringBefore('\t').toIntOrNull() == requestedUid }.toMutableList()
            rows.add(request)
            saveRecords(grantsFile, rows)
            saveRecords(requestsFile, records(requestsFile).filterNot { it.substringBefore('\t').toIntOrNull() == requestedUid })
            true
        }
    }

    override fun revokeAccess(requestedUid: Int): Boolean {
        if (!isManagerUid(Binder.getCallingUid())) return false
        return permissionLock.withLock {
            val old = records(grantsFile)
            val updated = old.filterNot { it.substringBefore('\t').toIntOrNull() == requestedUid }
            if (old == updated) false else { saveRecords(grantsFile, updated); true }
        }
    }

    override fun getAccessRequests(): Array<String> {
        if (!isManagerUid(Binder.getCallingUid())) return emptyArray()
        return records(requestsFile).toTypedArray()
    }

    override fun getGrantedApps(): Array<String> {
        if (!isManagerUid(Binder.getCallingUid())) return emptyArray()
        return records(grantsFile).toTypedArray()
    }

    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
        val callerUid = Binder.getCallingUid()
        if (code != IMaxUserService.Stub.TRANSACTION_requestAccess &&
            callerUid != authorizedAppUid && callerUid != 2000 && callerUid != 0 && callerUid !in grantedUids()) {
            reply?.writeException(SecurityException("MAX API access denied for UID $callerUid"))
            return true
        }
        return super.onTransact(code, data, reply, flags)
    }

    override fun getRuntimeInfo(): String {
        return "uid=${Process.myUid()}\npid=${Process.myPid()}\nandroid=${Build.VERSION.RELEASE}\nmodel=${Build.MODEL}"
    }

    override fun runDiagnostic(commandId: String): String {
        val command = when (commandId) {
            "identity" -> arrayOf("id")
            "android" -> arrayOf("getprop", "ro.build.version.release")
            "model" -> arrayOf("getprop", "ro.product.model")
            "storage" -> arrayOf("df", "-h", "/storage/emulated/0")
            "battery" -> arrayOf("dumpsys", "battery")
            "packages" -> arrayOf("pm", "list", "packages", "-3")
            "display-size" -> arrayOf("wm", "size")
            "display-density" -> arrayOf("wm", "density")
            "memory" -> arrayOf("cat", "/proc/meminfo")
            "processes" -> arrayOf("ps", "-A")
            else -> return "Comando não permitido."
        }

        return try {
            val process = ProcessBuilder(*command).redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().use { reader ->
                val result = StringBuilder()
                val buffer = CharArray(2048)
                var total = 0
                while (true) {
                    val count = reader.read(buffer)
                    if (count <= 0 || total >= 24000) break
                    val accepted = minOf(count, 24000 - total)
                    result.append(buffer, 0, accepted)
                    total += accepted
                }
                result.toString()
            }
            if (!process.waitFor(8, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                "Tempo limite excedido.\n$output"
            } else {
                "exit=${process.exitValue()}\n$output"
            }
        } catch (e: Exception) {
            "Falha ao executar diagnóstico: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    override fun executeShell(commandLine: String): String {
        val tokens = commandLine.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return "Digite um comando."
        if (tokens.size > 4) return "Comando recusado: formato não permitido."

        val executable = tokens[0]
        val allowedProperties = setOf(
            "ro.build.version.release", "ro.build.version.sdk", "ro.product.model",
            "ro.product.manufacturer", "ro.build.version.security_patch"
        )
        val command = when (executable) {
            "id", "whoami", "pwd", "date" -> if (tokens.size == 1) tokens.toTypedArray() else null
            "getprop" -> if (tokens.size == 2 && tokens[1] in allowedProperties) tokens.toTypedArray() else null
            "df" -> if (tokens.size == 2 && tokens[1] == "-h") tokens.toTypedArray()
                else if (tokens.size == 3 && tokens[1] == "-h" && isSharedStoragePath(tokens[2])) tokens.toTypedArray() else null
            "pm" -> if (tokens == listOf("pm", "list", "packages") || tokens == listOf("pm", "list", "packages", "-3")) tokens.toTypedArray() else null
            "dumpsys" -> if (tokens == listOf("dumpsys", "battery")) tokens.toTypedArray() else null
            "ls" -> if (tokens.size == 1 || (tokens.size == 2 && isSharedStoragePath(tokens[1]))) tokens.toTypedArray() else null
            else -> null
        } ?: return "Comando bloqueado. MAX Shell aceita apenas comandos de consulta previamente permitidos."

        return try {
            val process = ProcessBuilder(*command).redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().use { reader ->
                val result = StringBuilder()
                val buffer = CharArray(2048)
                var total = 0
                while (true) {
                    val count = reader.read(buffer)
                    if (count <= 0 || total >= 30000) break
                    val accepted = minOf(count, 30000 - total)
                    result.append(buffer, 0, accepted)
                    total += accepted
                }
                result.toString()
            }
            if (!process.waitFor(8, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                "Tempo limite excedido.\n$output"
            } else {
                "exit=${process.exitValue()}\n$output"
            }
        } catch (e: Exception) {
            "Falha: ${e.message ?: e.javaClass.simpleName}"
        }
    }


    override fun createDirectory(path: String): String {
        val target = safeSharedFile(path) ?: return "ERRO: caminho não permitido."
        return if (target.exists()) "ERRO: já existe." else if (target.mkdirs()) "Pasta criada." else "ERRO: não foi possível criar a pasta."
    }

    override fun deletePath(path: String): String {
        val target = safeSharedFile(path) ?: return "ERRO: caminho não permitido."
        val root = File("/storage/emulated/0").canonicalFile
        if (target == root) return "ERRO: a raiz do armazenamento não pode ser excluída."
        if (!target.exists()) return "ERRO: item não encontrado."
        return if (deleteTree(target, 0)) "Item excluído." else "ERRO: falha ao excluir item."
    }

    override fun renamePath(path: String, newName: String): String {
        val target = safeSharedFile(path) ?: return "ERRO: caminho não permitido."
        val cleanName = newName.trim()
        if (cleanName.isBlank() || cleanName == "." || cleanName == ".." || cleanName.contains("/") || cleanName.contains("\\")) return "ERRO: nome inválido."
        val parent = target.parentFile ?: return "ERRO: pasta pai inválida."
        val destination = File(parent, cleanName)
        if (destination.exists()) return "ERRO: já existe um item com esse nome."
        return if (target.renameTo(destination)) "Item renomeado." else "ERRO: não foi possível renomear."
    }

    override fun copyPath(source: String, destination: String): String {
        val from = safeSharedFile(source) ?: return "ERRO: origem não permitida."
        val to = safeSharedFile(destination) ?: return "ERRO: destino não permitido."
        if (!from.exists()) return "ERRO: origem não encontrada."
        if (to.exists()) return "ERRO: destino já existe."
        if (from.isDirectory && to.path.startsWith(from.path + File.separator)) return "ERRO: destino não pode ficar dentro da origem."
        return try {
            copyTree(from, to, intArrayOf(0), 0)
            "Cópia concluída."
        } catch (e: Exception) {
            deleteTree(to, 0)
            "ERRO na cópia: ${e.message ?: "falha de leitura/escrita"}"
        }
    }

    override fun movePath(source: String, destination: String): String {
        val from = safeSharedFile(source) ?: return "ERRO: origem não permitida."
        val to = safeSharedFile(destination) ?: return "ERRO: destino não permitido."
        if (!from.exists()) return "ERRO: origem não encontrada."
        if (to.exists()) return "ERRO: destino já existe."
        if (from.isDirectory && to.path.startsWith(from.path + File.separator)) return "ERRO: destino não pode ficar dentro da origem."
        if (from == File("/storage/emulated/0").canonicalFile) return "ERRO: operação bloqueada na raiz."
        return if (from.renameTo(to)) "Movido com sucesso." else {
            val result = copyPath(source, destination)
            if (result.startsWith("ERRO")) result else if (deleteTree(from, 0)) "Movido com sucesso." else "Cópia concluída, mas não foi possível remover a origem."
        }
    }



    override fun readTextFile(path: String): String {
        val file = safeSharedFile(path) ?: return "ERRO: caminho não permitido."
        if (!file.exists() || !file.isFile) return "ERRO: arquivo não encontrado."
        if (file.length() > 512L * 1024L) return "ERRO: arquivos do MAX Text Editor via Shizuku têm limite de 512 KB."
        return try {
            file.readText(Charsets.UTF_8)
        } catch (e: Exception) {
            "ERRO: não foi possível ler o arquivo: ${e.message}"
        }
    }

    override fun writeTextFile(path: String, content: String): String {
        val file = safeSharedFile(path) ?: return "ERRO: caminho não permitido."
        if (!file.exists() || !file.isFile) return "ERRO: arquivo não encontrado."
        if (content.toByteArray(Charsets.UTF_8).size > 512 * 1024) return "ERRO: limite de 512 KB excedido."
        val parent = file.parentFile ?: return "ERRO: pasta do arquivo inválida."
        val temp = File(parent, ".${file.name}.max-tmp")
        val backup = File(parent, ".${file.name}.max-backup")
        if (temp.exists() || backup.exists()) return "ERRO: operação anterior deixou arquivos temporários; verifique a pasta."
        return try {
            temp.writeText(content, Charsets.UTF_8)
            if (!file.renameTo(backup)) {
                temp.delete()
                return "ERRO: Android não permitiu substituir o arquivo original."
            }
            if (!temp.renameTo(file)) {
                backup.renameTo(file)
                temp.delete()
                return "ERRO: não foi possível concluir a gravação; original restaurado quando possível."
            }
            backup.delete()
            "Arquivo salvo com segurança."
        } catch (e: Exception) {
            temp.delete()
            if (backup.exists() && !file.exists()) backup.renameTo(file)
            "ERRO ao salvar: ${e.message}"
        }
    }

    override fun getFileInfo(path: String): String {
        val file = safeSharedFile(path) ?: return "ERRO: caminho não permitido."
        if (!file.exists()) return "ERRO: item não encontrado."
        return try {
            val modified = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(file.lastModified()))
            val type = if (file.isDirectory) "Pasta" else "Arquivo"
            val size = if (file.isFile) file.length() else directorySize(file, 0)
            "Nome: ${file.name}\nTipo: $type\nCaminho: ${file.absolutePath}\nTamanho: $size bytes\nÚltima modificação: $modified\nLegível: ${file.canRead()}\nGravável: ${file.canWrite()}"
        } catch (e: Exception) { "ERRO: ${e.message}" }
    }

    private fun directorySize(file: File, depth: Int): Long {
        if (depth > 32) return 0L
        val children = file.listFiles() ?: return 0L
        var total = 0L
        for (child in children) total += if (child.isDirectory) directorySize(child, depth + 1) else child.length()
        return total
    }

    override fun searchFiles(root: String, query: String): Array<String> {
        val base = safeSharedFile(root) ?: return arrayOf("ERRO: caminho não permitido.")
        val needle = query.trim()
        if (!base.isDirectory || needle.isBlank()) return arrayOf("ERRO: informe uma pasta e um termo de pesquisa.")
        val results = ArrayList<String>()
        fun walk(dir: File, depth: Int) {
            if (depth > 20 || results.size >= 500) return
            val children = dir.listFiles() ?: return
            for (child in children) {
                if (child.name.contains(needle, ignoreCase = true)) results.add((if (child.isDirectory) "DIR" else "FILE") + "\t" + (if (child.isFile) child.length() else 0L) + "\t" + child.lastModified() + "\t" + child.absolutePath)
                if (child.isDirectory && !child.name.startsWith(".")) walk(child, depth + 1)
                if (results.size >= 500) return
            }
        }
        walk(base, 0)
        return results.toTypedArray()
    }

    override fun createZip(source: String, destinationZip: String): String {
        val from = safeSharedFile(source) ?: return "ERRO: origem não permitida."
        val dest = safeSharedFile(destinationZip) ?: return "ERRO: destino não permitido."
        if (!from.exists() || dest.exists() || dest.isDirectory || !dest.name.endsWith(".zip", true)) return "ERRO: origem ou destino inválido."
        if (from.isDirectory && dest.path.startsWith(from.path + File.separator)) return "ERRO: ZIP não pode ser criado dentro da origem."
        return try {
            java.util.zip.ZipOutputStream(dest.outputStream().buffered()).use { zip ->
                fun add(file: File, name: String, depth: Int) {
                    if (depth > 32) throw IllegalStateException("profundidade máxima excedida")
                    if (file.isDirectory) {
                        val dirName = if (name.endsWith("/")) name else "$name/"
                        zip.putNextEntry(java.util.zip.ZipEntry(dirName)); zip.closeEntry()
                        file.listFiles()?.forEach { child -> add(child, dirName + child.name, depth + 1) }
                            ?: throw IllegalStateException("sem acesso à pasta")
                    } else {
                        zip.putNextEntry(java.util.zip.ZipEntry(name))
                        file.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
                add(from, from.name, 0)
            }
            "Arquivo ZIP criado."
        } catch (e: Exception) { dest.delete(); "ERRO ao compactar: ${e.message}" }
    }

    override fun extractZip(sourceZip: String, destinationDirectory: String): String {
        val archive = safeSharedFile(sourceZip) ?: return "ERRO: ZIP não permitido."
        val dest = safeSharedFile(destinationDirectory) ?: return "ERRO: destino não permitido."
        if (!archive.isFile || !archive.name.endsWith(".zip", true) || !dest.isDirectory) return "ERRO: selecione um ZIP e uma pasta de destino existente."
        var count = 0
        var totalExpandedBytes = 0L
        return try {
            java.util.zip.ZipInputStream(archive.inputStream().buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (++count > 10000) throw IllegalStateException("limite de entradas excedido")
                    val output = File(dest, entry.name).canonicalFile
                    if (output.path != dest.canonicalPath && !output.path.startsWith(dest.canonicalPath + File.separator)) throw SecurityException("entrada ZIP com caminho inválido")
                    if (entry.isDirectory) {
                        if (!output.exists() && !output.mkdirs()) throw IllegalStateException("não foi possível criar pasta")
                    } else {
                        output.parentFile?.let { if (!it.exists() && !it.mkdirs()) throw IllegalStateException("não foi possível criar pasta") }
                        if (output.exists()) throw IllegalStateException("destino já contém: ${entry.name}")
                        output.outputStream().buffered().use { out ->
                            val buffer = ByteArray(8192)
                            while (true) {
                                val read = zip.read(buffer)
                                if (read < 0) break
                                totalExpandedBytes += read
                                if (totalExpandedBytes > 1024L * 1024L * 1024L) throw IllegalStateException("limite de extração de 1 GB excedido")
                                out.write(buffer, 0, read)
                            }
                        }
                    }
                    zip.closeEntry()
                }
            }
            "ZIP extraído."
        } catch (e: Exception) { "ERRO ao extrair: ${e.message}" }
    }


    private fun trashDirectory(): File = File("/storage/emulated/0/.MAX_Trash")

    override fun trashPath(path: String): String {
        val target = safeSharedFile(path) ?: return "ERRO: caminho não permitido."
        val root = File("/storage/emulated/0").canonicalFile
        val trash = trashDirectory()
        if (!target.exists() || target == root || target == trash || target.path.startsWith(trash.path + File.separator)) return "ERRO: item inválido para a lixeira."
        return try {
            if (!trash.exists() && !trash.mkdirs()) return "ERRO: não foi possível criar a lixeira."
            val id = System.currentTimeMillis().toString() + "_" + java.util.UUID.randomUUID().toString().take(8)
            val payload = File(trash, id + ".item")
            val metadata = File(trash, id + ".meta")
            if (!target.renameTo(payload)) return "ERRO: Android não permitiu mover o item para a lixeira."
            try {
                val encoded = android.util.Base64.encodeToString(target.absolutePath.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
                metadata.writeText(encoded, Charsets.UTF_8)
            } catch (e: Exception) {
                payload.renameTo(target)
                throw e
            }
            "Movido para a Lixeira MAX."
        } catch (e: Exception) { "ERRO: ${e.message}" }
    }

    override fun listTrash(): Array<String> {
        val trash = trashDirectory()
        if (!trash.exists()) return emptyArray()
        return trash.listFiles()?.filter { it.name.endsWith(".item") }?.map { item ->
            val id = item.name.removeSuffix(".item")
            val meta = File(trash, id + ".meta")
            val original = runCatching {
                String(android.util.Base64.decode(meta.readText(Charsets.UTF_8), android.util.Base64.DEFAULT), Charsets.UTF_8)
            }.getOrDefault("")
            "TRASH\\t$id\\t${item.name.removeSuffix(".item")}\\t$original\\t${item.length()}"
        }?.toTypedArray() ?: emptyArray()
    }

    override fun restoreTrash(trashId: String): String {
        if (!trashId.matches(Regex("[0-9]+_[a-f0-9-]{8}"))) return "ERRO: identificador inválido."
        val trash = trashDirectory()
        val item = File(trash, "$trashId.item")
        val meta = File(trash, "$trashId.meta")
        if (!item.exists() || !meta.exists()) return "ERRO: item não encontrado na lixeira."
        return try {
            val originalPath = String(android.util.Base64.decode(meta.readText(Charsets.UTF_8), android.util.Base64.DEFAULT), Charsets.UTF_8)
            val destination = safeSharedFile(originalPath) ?: return "ERRO: caminho original não permitido."
            if (destination.exists()) return "ERRO: já existe um item no local original. Renomeie ou mova o item atual antes de restaurar."
            destination.parentFile?.let { if (!it.exists() && !it.mkdirs()) return "ERRO: não foi possível recriar a pasta original." }
            if (!item.renameTo(destination)) return "ERRO: não foi possível restaurar."
            meta.delete()
            "Item restaurado para ${destination.absolutePath}."
        } catch (e: Exception) { "ERRO: ${e.message}" }
    }

    override fun permanentlyDeleteTrash(trashId: String): String {
        if (!trashId.matches(Regex("[0-9]+_[a-f0-9-]{8}"))) return "ERRO: identificador inválido."
        val trash = trashDirectory()
        val item = File(trash, "$trashId.item")
        val meta = File(trash, "$trashId.meta")
        if (!item.exists()) return "ERRO: item não encontrado."
        return if (deleteTree(item, 0)) {
            meta.delete()
            "Item removido permanentemente."
        } else "ERRO: não foi possível excluir o item."
    }


    override fun createVersionedBackup(source: String, backupDirectory: String): String {
        val from = safeSharedFile(source) ?: return "ERRO: origem não permitida."
        val folder = safeSharedFile(backupDirectory) ?: return "ERRO: pasta de backup não permitida."
        if (!from.exists()) return "ERRO: origem não encontrada."
        if (from.isDirectory && folder.path.startsWith(from.path + File.separator)) return "ERRO: o backup não pode ficar dentro da própria origem."
        return try {
            if (!folder.exists() && !folder.mkdirs()) return "ERRO: não foi possível criar a pasta de backups."
            if (!folder.isDirectory) return "ERRO: destino não é uma pasta."
            val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date())
            val base = from.name.ifBlank { "root" }.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            var destination = File(folder, "${base}_${stamp}")
            var suffix = 1
            while (destination.exists()) { destination = File(folder, "${base}_${stamp}_${suffix++}") }
            copyTree(from, destination, intArrayOf(0), 0)
            "BACKUP_OK\\t${destination.absolutePath}"
        } catch (e: Exception) { "ERRO ao criar versão: ${e.message ?: "falha de cópia"}" }
    }

    override fun listBackupVersions(backupDirectory: String): Array<String> {
        val folder = safeSharedFile(backupDirectory) ?: return arrayOf("ERRO: pasta não permitida.")
        if (!folder.exists()) return emptyArray()
        if (!folder.isDirectory) return arrayOf("ERRO: destino não é uma pasta.")
        return folder.listFiles()?.sortedByDescending { it.lastModified() }?.take(500)?.map { file ->
            val size = if (file.isFile) file.length() else directorySize(file, 0)
            "${file.absolutePath}\\t${file.lastModified()}\\t$size"
        }?.toTypedArray() ?: emptyArray()
    }


    override fun forceStopPackage(packageName: String): String {
        val clean = packageName.trim()
        if (!clean.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+"))) return "ERRO: nome de pacote inválido."
        if (clean == "com.android.systemui" || clean == "android" || clean == "com.eouser.shizukumax") return "ERRO: pacote protegido pelo MAX."
        return try {
            val process = ProcessBuilder("am", "force-stop", clean).redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().use { it.readText().take(4000) }
            if (!process.waitFor(8, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                "ERRO: tempo limite ao solicitar parada."
            } else if (process.exitValue() == 0) "Solicitação de parada enviada para $clean." else "ERRO: ${output.ifBlank { "Android recusou a operação." }}"
        } catch (e: Exception) { "ERRO: ${e.message}" }
    }

    private fun safeSharedFile(path: String): File? = try {
        val root = File("/storage/emulated/0").canonicalFile
        val candidate = File(path).canonicalFile
        if (candidate.path == root.path || candidate.path.startsWith(root.path + File.separator)) candidate else null
    } catch (_: Exception) { null }

    private fun deleteTree(file: File, depth: Int): Boolean {
        if (depth > 32) return false
        if (file.isDirectory) {
            val children = file.listFiles() ?: return false
            for (child in children) if (!deleteTree(child, depth + 1)) return false
        }
        return file.delete()
    }

    private fun copyTree(source: File, destination: File, count: IntArray, depth: Int) {
        if (depth > 32 || ++count[0] > 10000) throw IllegalStateException("limite de cópia excedido")
        if (source.isDirectory) {
            if (!destination.mkdirs()) throw IllegalStateException("não foi possível criar pasta")
            val children = source.listFiles() ?: throw IllegalStateException("sem acesso à pasta")
            for (child in children) copyTree(child, File(destination, child.name), count, depth + 1)
        } else {
            if (source.length() > 512L * 1024L * 1024L) throw IllegalStateException("arquivo acima do limite de 512 MB")
            source.inputStream().use { input -> destination.outputStream().use { output -> input.copyTo(output) } }
        }
    }

    private fun isSharedStoragePath(path: String): Boolean {
        return try {
            val root = File("/storage/emulated/0").canonicalFile
            val target = File(path).canonicalFile
            target.path == root.path || target.path.startsWith(root.path + File.separator)
        } catch (_: Exception) {
            false
        }
    }

    override fun listDirectory(path: String): Array<String> {
        return try {
            val target = File(path).canonicalFile
            val storage = File("/storage/emulated/0").canonicalFile
            val roots = listOf(storage)
            val allowed = roots.any { root ->
                target.path == root.path || target.path.startsWith(root.path + File.separator)
            }
            if (!allowed) return arrayOf("ERRO: caminho fora do armazenamento compartilhado.")
            if (!target.exists()) return arrayOf("ERRO: pasta não encontrada ou sem acesso.")
            if (!target.isDirectory) return arrayOf("ERRO: o caminho não é uma pasta.")

            val entries = target.listFiles() ?: return arrayOf("ERRO: acesso negado.")
            entries.sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
                .take(300)
                .map { file ->
                    val kind = if (file.isDirectory) "DIR" else "FILE"
                    val size = if (file.isFile) file.length().toString() else "-"
                    "$kind\t$size\t${file.lastModified()}\t${file.name}"
                }.toTypedArray()
        } catch (e: Exception) {
            arrayOf("ERRO: ${e.message ?: e.javaClass.simpleName}")
        }
    }
}
