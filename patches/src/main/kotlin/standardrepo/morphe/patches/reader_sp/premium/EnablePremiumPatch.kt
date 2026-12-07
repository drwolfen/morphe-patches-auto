/**
 * Copyright 2026 crackpipe
 * Hand-written for wsj.reader_sp v15.14.0.44975.
 */

package standardrepo.morphe.patches.reader_sp.premium

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.removeInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.util.returnEarly
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction11n
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.TypeReference
import standardrepo.morphe.compatibility.Compat

/**
 * Enable subscriber access (unlimited articles, no article paywall).
 *
 * 15.14.0 splits the decision in two layers:
 * - PaywallDecisionResponseJsonKt.toPaywallDecision maps the GraphQL response to a domain
 *   `PaywallDecision(jwt: String, accessGranted: Z, paywall: Paywall,
 *    pianoAuthSyncJwt: String, abUuid: String)`. It computes `accessGranted` as "jwt non-empty"
 *   and moves it into constructor arg v2 right before invoke-direct/range {v0..v5}; both branches
 *   (ab-uuid null / present) converge on that move. Replacing only that one `move v2, v4` with
 *   `const/4 v2, 0x1` keeps every server-provided field intact (real jwt/piano/ab uuid are still
 *   forwarded to Piano + analytics), so downstream fetches that reuse the decision token keep
 *   working while the article roadblock sees a granted subscription.
 * - DJAccessControlService.hasPrimaryAccess() recomputes the same entitlement through the
 *   SUBSCRIPTION AccessType and gates markets/watchlist/ePaper-style surfaces;
 *   isRegistrationGated() draws the sign-in wall over them. Pin both to unlocked/false.
 */
val enablePremiumPatch = bytecodePatch(
    name = "Enable Super",
    description = "Unlocks The Wall Street Journal subscriber access: full articles without paywall, plus markets, watchlist and ePaper gating that reads the primary-access predicate."
) {
    compatibleWith(Compat.READER_SP)
    extendWith("extensions/wsj.mpe")

    execute {
        // 1. Domain decision mapper -> force only the boolean arg, preserve all server fields.
        PaywallDecisionMapperFingerprint.method.apply {
            var patched = false
            for ((index, instruction) in implementation!!.instructions.withIndex()) {
                val two = instruction as? TwoRegisterInstruction ?: continue
                if (two.opcode == Opcode.MOVE && two.registerA == 2 && two.registerB == 4) {
                    replaceInstruction(index, "const/4 v2, 0x1")
                    patched = true
                    break
                }
            }
            check(patched) { "toPaywallDecision boolean move not found" }
        }

        // 2. Access-control predicates consumed by non-article surfaces.
        HasPrimaryAccessFingerprint.method.returnEarly(true)
        IsRegistrationGatedFingerprint.method.returnEarly(false)

        // 3. Always ask the paywall decision service for a permanently-free article so it mints
        //    a temp JWT scoped to that free id (the real requested id stays in the query).
        PaywallRequestJsonFingerprint.method.apply {
            var at = -1
            for ((index, instruction) in implementation!!.instructions.withIndex()) {
                if (instruction.opcode != Opcode.NEW_INSTANCE) continue
                val ref = (instruction as? ReferenceInstruction)?.reference as? TypeReference ?: continue
                if (ref.toString() == "Lcom/dowjones/paywall/content_access/data/remote/Content;") {
                    at = index
                    break
                }
            }
            check(at >= 0) { "PaywallDecisionRequest Content construction not found" }
            addInstructions(
                at,
                """
                const-string/jumbo v3, "https://www.wsj.com/opinion/santas-got-a-brand-new-labubu-65a31794"
                const-string/jumbo v4, "SB12235076071078073574604593606383028878110"
                """
            )
        }

        // 4. Disable Apollo auto persisted queries: requests become POST document bodies, whose
        //    gateway path does not compare JWT content id with the query variables id.
        ApolloClientProviderFingerprint.method.apply {
            var call = -1
            for ((index, instruction) in implementation!!.instructions.withIndex()) {
                val ref = (instruction as? ReferenceInstruction)?.reference as? MethodReference ?: continue
                if (ref.name == "autoPersistedQueries\$default") {
                    call = index
                    break
                }
            }
            check(call >= 0) { "ApolloClient autoPersistedQueries call not found" }
            var patched = false
            for (i in (call - 1) downTo maxOf(0, call - 12)) {
                val insn = implementation!!.instructions[i] as? OneRegisterInstruction ?: continue
                if (insn.opcode == Opcode.CONST_4 && insn.registerA == 3) {
                    replaceInstruction(i, "const/4 v3, 0x0")
                    patched = true
                } else if (insn.opcode == Opcode.CONST_4 && insn.registerA == 4 &&
                    (insn as com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction).narrowLiteral != 0
                ) {
                    replaceInstruction(i, "const/4 v4, 0x0")
                    patched = true
                }
            }
            check(patched) { "autoPersistedQueries default mask not found" }
        }

        // 5. For ArticleContent operations only, attach the cached guest JWT instead of the app's
        //    own token (which is minted for a gated id / absent before sign-in).
        AccessTokenAddHeaderFingerprint.method.apply {
            addInstructions(
                0,
                """
                iget-object v0, p1, Lcom/apollographql/apollo/api/ApolloRequest${'$'}Builder;->a:Lcom/apollographql/apollo/api/Operation;
                if-eqz v0, :cpwsj_done
                invoke-interface {v0}, Lcom/apollographql/apollo/api/Operation;->name()Ljava/lang/String;
                move-result-object v0
                const-string/jumbo v1, "ArticleContent"
                invoke-virtual {v0, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                move-result v2
                if-eqz v2, :cpwsj_done
                invoke-static {}, Lstandardrepo/morphe/extension/wsj/CpToken;->get()Ljava/lang/String;
                move-result-object p2
                :cpwsj_done
                """
            )
        }
    }
}
