package halotukozak.mcodec

import halotukozak.commons.{Branch, SingletonBranch}

import scala.quoted.*

/** The type of a branch whose type constructor is forgotten: only `isFailed` and `empty` are used, on erased values. */
private[mcodec] type AnyBranch = SingletonBranch[[X] =>> Any]

/**
 * The `SingletonBranch` of the field type `H`: for a `T | Null` (`Null` in any position of the union) or for any `F[A]`
 * that has an instance; `null` when there is none.
 */
inline def emptyBranchOf[H]: AnyBranch | Null = ${ emptyBranchOfImpl[H] }

private def emptyBranchOfImpl[H: Type](using Quotes): Expr[AnyBranch | Null] =
  import quotes.reflect.*
  def erased(branch: Expr[SingletonBranch[?]]): Expr[AnyBranch | Null] = '{ $branch.asInstanceOf[AnyBranch] }
  // With explicit nulls `Null <:< H` holds when `H` admits `null`; `Any` does too, but it is not a `Maybe`.
  if TypeRepr.of[Null] <:< TypeRepr.of[H] && !(TypeRepr.of[Any] <:< TypeRepr.of[H]) then erased('{ Branch.maybeBranch })
  else
    TypeRepr.of[H].dealias match
      case AppliedType(constructor, List(_)) =>
        constructor.asType match
          case '[type f[_]; f] => Expr.summon[SingletonBranch[f]].fold('{ null })(erased)
      case _ => '{ null }
