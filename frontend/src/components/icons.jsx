/** One line-icon set (Lucide) for the whole app, so every icon has the same stroke, size and colour. */
import {
  ChefHat, Drill, Dumbbell, Hammer, Landmark, MapPin, PartyPopper, Puzzle, Sparkles, Trophy, Waves, Wrench, Zap,
} from 'lucide-react'
import { CATEGORIES } from '../format.js'

export const CAT_ICONS = {
  COOK: ChefHat, MAID: Sparkles, ELECTRICIAN: Zap, PLUMBER: Wrench, CARPENTER: Hammer, OTHER_REPAIR: Drill,
}

export const AMENITY_ICONS = {
  POOL: Waves, GYM: Dumbbell, COURT: Trophy, CLUBHOUSE: Landmark, PLAY_AREA: Puzzle, HALL: PartyPopper, OTHER: MapPin,
}

/** An icon sized to the text around it. */
export function Ic({ as: C, size = '1.1em', className = '', ...rest }) {
  if (!C) return null
  return <C className={`ic ${className}`} size={size} strokeWidth={2.1} aria-hidden="true" {...rest} />
}

/** "[chef hat] Cook" */
export function CatLabel({ c }) {
  return <span className="with-ic"><Ic as={CAT_ICONS[c]} />{CATEGORIES[c]?.label ?? c}</span>
}

export function AmenityIcon({ type, ...rest }) {
  return <Ic as={AMENITY_ICONS[type] ?? MapPin} {...rest} />
}
